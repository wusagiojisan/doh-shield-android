package com.wesleywei.dohshield.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.net.VpnService
import androidx.core.app.NotificationCompat
import com.wesleywei.dohshield.MainActivity
import com.wesleywei.dohshield.core.dns.BootstrapDnsResolver
import com.wesleywei.dohshield.core.dns.DnsCache
import com.wesleywei.dohshield.core.dns.DohResolver
import com.wesleywei.dohshield.core.network.DohClient
import com.wesleywei.dohshield.core.network.DohServers
import com.wesleywei.dohshield.core.network.DynamicBootstrapDns
import com.wesleywei.dohshield.R
import com.wesleywei.dohshield.core.util.Constants
import com.wesleywei.dohshield.data.preferences.UserPreferencesRepository
import com.wesleywei.dohshield.data.repository.DnsLogRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.InetAddress
import java.net.URL
import javax.inject.Inject

@AndroidEntryPoint
class DohVpnService : VpnService() {

    companion object {
        const val ACTION_START = "com.wesleywei.dohshield.ACTION_START"
        const val ACTION_STOP = "com.wesleywei.dohshield.ACTION_STOP"
    }

    @Inject lateinit var dohClient: DohClient
    @Inject lateinit var connectionManager: VpnConnectionManager
    @Inject lateinit var preferencesRepository: UserPreferencesRepository
    @Inject lateinit var dnsLogRepository: DnsLogRepository
    @Inject lateinit var dynamicBootstrapDns: DynamicBootstrapDns

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val dnsCache = DnsCache()
    private var vpnEngine: VpnEngine? = null

    @Volatile private var queryLogEnabled = false

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        // 持續監聽查詢紀錄設定，開關切換即時生效
        preferencesRepository.userPreferences
            .onEach { queryLogEnabled = it.queryLogEnabled }
            .launchIn(serviceScope)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> startVpn()
            ACTION_STOP -> stopVpn()
            null -> startVpn()  // 系統因 START_STICKY 重啟，自動恢復 VPN
        }
        return START_STICKY
    }

    private fun startVpn() {
        serviceScope.launch {
            try {
                connectionManager.updateState(VpnState.Connecting)
                startForeground(Constants.NOTIFICATION_ID, buildNotification())

                val prefs = preferencesRepository.userPreferences.first()
                val primaryUrl = if (prefs.useCustomServer && prefs.customServerUrl.isNotBlank()) {
                    prefs.customServerUrl.trim()
                } else {
                    prefs.selectedServerUrl
                }

                // Fallback 伺服器：若主要是 Cloudflare 則用 Google，否則用 Cloudflare
                val fallbackUrl = if (primaryUrl == DohServers.CLOUDFLARE.url) {
                    DohServers.GOOGLE.url
                } else {
                    DohServers.CLOUDFLARE.url
                }

                connectionManager.resetStats()
                connectionManager.setCurrentServer(DohServers.urlToDisplayName(primaryUrl))

                // 自訂伺服器：在 VPN 路由生效前預先解析 hostname → IP 存入 bootstrap DNS
                // 原因：VPN 啟動後系統 DNS 指向 10.0.0.2，OkHttp 解析自訂 hostname 會迴圈失敗
                // 解法：establish() 之前 DNS 仍正常，解析完快取，之後 OkHttp 直接用 IP
                if (prefs.useCustomServer && prefs.customServerUrl.isNotBlank()) {
                    preResolveCustomServer(prefs.customServerUrl)
                }

                val tunFd = buildVpnInterface(prefs.excludedApps) ?: run {
                    connectionManager.updateState(VpnState.Error(getString(R.string.vpn_error_interface)))
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    return@launch
                }

                val resolver = DohResolver(
                    dohClient = dohClient,
                    dnsCache = dnsCache,
                    primaryServerUrl = primaryUrl,
                    fallbackServerUrl = fallbackUrl,
                    onQueryLogged = { domain, type, cached, responseTimeMs, resolvedBy ->
                        serviceScope.launch {
                            // 記憶體計數器始終更新（統計卡片來源）
                            connectionManager.onQueryResolved(cached, responseTimeMs)
                            // 僅在開啟查詢紀錄時寫入 DB
                            if (queryLogEnabled) {
                                dnsLogRepository.logQuery(domain, type, cached, responseTimeMs, resolvedBy)
                            }
                        }
                    }
                )

                vpnEngine = VpnEngine(tunFd = tunFd, resolver = resolver)
                vpnEngine?.start()
                connectionManager.updateState(VpnState.Connected)
            } catch (e: Exception) {
                connectionManager.updateState(VpnState.Error(e.message ?: getString(R.string.vpn_error_unknown)))
                stopForeground(STOP_FOREGROUND_REMOVE)
            }
        }
    }

    private fun stopVpn() {
        vpnEngine?.stop()
        vpnEngine = null
        connectionManager.updateState(VpnState.Disconnected)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    /**
     * 系統撤銷 VPN 授權時呼叫（例如使用者在系統設定關閉 VPN）
     */
    override fun onRevoke() {
        stopVpn()
        super.onRevoke()
    }

    /**
     * 在 establish() 之前解析自訂伺服器 hostname，存入 DynamicBootstrapDns。
     * 此時 VPN 路由尚未生效，系統 DNS 正常可用。
     * 若解析失敗（網路問題），VPN 仍正常啟動，但自訂伺服器可能無法使用。
     */
    private suspend fun preResolveCustomServer(serverUrl: String) {
        val hostname = try { URL(serverUrl).host.trim() } catch (_: Exception) { return }
        if (hostname.isBlank()) return
        // 先試系統 DNS（走 router，通常較快）
        // 失敗（router 擋住或解析失敗）再直接向 8.8.8.8 查詢
        val addresses = try {
            withContext(Dispatchers.IO) { InetAddress.getAllByName(hostname).toList() }
                .takeIf { it.isNotEmpty() }
        } catch (_: Exception) { null }
            ?: BootstrapDnsResolver.resolve(hostname)
        if (addresses != null) {
            dynamicBootstrapDns.addOverride(hostname, addresses)
            android.util.Log.d("DohVpnService", "Pre-resolved $hostname → $addresses")
        } else {
            android.util.Log.w("DohVpnService", "Bootstrap DNS failed for $hostname, fallback will handle queries")
        }
    }

    private fun buildVpnInterface(excludedApps: Set<String> = emptySet()) = Builder()
        .setSession("DOH Shield")
        // IPv4：介面 10.0.0.1/30，路由整個 /30 子網路進 TUN，DNS server 設為 10.0.0.2
        // 關鍵：介面地址 (10.0.0.1) 與 DNS server (10.0.0.2) 必須不同，
        // 否則 OS 會把 DNS 查詢視為本機迴環，不會寫入 TUN fd
        .addAddress(Constants.VPN_ADDRESS, Constants.VPN_ROUTE_PREFIX)
        .addRoute(Constants.VPN_ROUTE, Constants.VPN_ROUTE_PREFIX)
        .addDnsServer(Constants.VPN_DNS_SERVER)
        // IPv6（讓 IPv6 DNS 查詢也能被攔截）
        .addAddress(Constants.VPN_ADDRESS_IPV6, Constants.VPN_ROUTE_PREFIX_IPV6)
        .addRoute(Constants.VPN_ROUTE_IPV6, Constants.VPN_ROUTE_PREFIX_IPV6)
        .addDnsServer(Constants.VPN_DNS_SERVER_IPV6)
        // App 自身流量不走 VPN（防止 DNS 查詢 DoH 伺服器時造成迴圈）
        .addDisallowedApplication(packageName)
        .apply {
            // 使用者選擇排除的 App（不走 VPN，避免被偵測）
            excludedApps.forEach { pkg ->
                try { addDisallowedApplication(pkg) } catch (_: Exception) {}
            }
        }
        .setMtu(Constants.TUN_MTU)
        .setBlocking(true)
        .establish()

    override fun onDestroy() {
        vpnEngine?.stop()
        vpnEngine = null
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            Constants.NOTIFICATION_CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notification_channel_desc)
            setSound(null, null)
            enableVibration(false)
        }
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val pendingIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, Constants.NOTIFICATION_CHANNEL_ID)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(getString(R.string.notification_content))
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }
}

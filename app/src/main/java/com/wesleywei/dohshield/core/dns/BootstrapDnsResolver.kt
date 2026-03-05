package com.wesleywei.dohshield.core.dns

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xbill.DNS.ARecord
import org.xbill.DNS.DClass
import org.xbill.DNS.Message
import org.xbill.DNS.Name
import org.xbill.DNS.Record
import org.xbill.DNS.Section
import org.xbill.DNS.Type
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

/**
 * 透過 UDP socket 直接向指定 DNS 伺服器查詢 hostname。
 *
 * 用途：VPN 啟動前，系統 DNS（Wi-Fi router）可能無法解析自訂 DoH 伺服器的 hostname，
 * 改向 8.8.8.8 / 1.1.1.1 直接查詢，繞過 router DNS 限制。
 *
 * 注意：呼叫時如果 VPN 已啟動，必須在呼叫前對 socket 執行 vpnService.protect()，
 *       才能繞過 VPN 路由。本函式在 establish() 之前使用，VPN 尚未生效，
 *       因此不需要 protect()。
 */
object BootstrapDnsResolver {

    private val FALLBACK_DNS_SERVERS = listOf("8.8.8.8", "1.1.1.1")
    private const val TAG = "BootstrapDnsResolver"

    suspend fun resolve(hostname: String, timeoutMs: Int = 3000): List<InetAddress>? =
        withContext(Dispatchers.IO) {
            for (dnsServer in FALLBACK_DNS_SERVERS) {
                val result = queryServer(hostname, dnsServer, timeoutMs)
                if (result != null) {
                    Log.d(TAG, "Resolved $hostname via $dnsServer → $result")
                    return@withContext result
                }
            }
            Log.w(TAG, "Failed to resolve $hostname via all fallback DNS servers")
            null
        }

    private fun queryServer(
        hostname: String,
        dnsServerIp: String,
        timeoutMs: Int
    ): List<InetAddress>? {
        return try {
            // 用 dnsjava 建立標準 DNS A record 查詢封包
            val name = Name.fromString("$hostname.")
            val query = Message.newQuery(Record.newRecord(name, Type.A, DClass.IN))
            val queryBytes = query.toWire()

            // 直接向 dnsServerIp:53 發 UDP 查詢（不經過系統 DNS resolver）
            val socket = DatagramSocket()
            socket.use {
                it.soTimeout = timeoutMs
                val serverAddr = InetAddress.getByName(dnsServerIp) // numeric IP，不做 DNS lookup
                it.send(DatagramPacket(queryBytes, queryBytes.size, serverAddr, 53))

                val buf = ByteArray(512)
                val recv = DatagramPacket(buf, buf.size)
                it.receive(recv)

                val response = Message(recv.data.copyOf(recv.length))
                response.getSection(Section.ANSWER)
                    .filterIsInstance<ARecord>()
                    .map { record -> record.address }
                    .takeIf { list -> list.isNotEmpty() }
            }
        } catch (e: Exception) {
            Log.w(TAG, "DNS query to $dnsServerIp failed: ${e.message}")
            null
        }
    }
}

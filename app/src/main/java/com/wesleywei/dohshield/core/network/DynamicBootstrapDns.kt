package com.wesleywei.dohshield.core.network

import okhttp3.Dns
import java.net.InetAddress
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 可動態更新的 OkHttp DNS 解析器。
 *
 * - 靜態項目：已知 DoH 伺服器的硬編碼 IP（防迴圈）
 * - 動態項目：VPN 啟動前解析自訂伺服器 hostname 並快取
 *
 * 查找優先順序：靜態 > 動態 > 系統 DNS
 */
@Singleton
class DynamicBootstrapDns @Inject constructor() : Dns {

    private val staticEntries: Map<String, List<InetAddress>> = mapOf(
        "cloudflare-dns.com" to listOf(
            InetAddress.getByName("1.1.1.1"),
            InetAddress.getByName("1.0.0.1")
        ),
        "dns.google" to listOf(
            InetAddress.getByName("8.8.8.8"),
            InetAddress.getByName("8.8.4.4")
        ),
        "dns.quad9.net" to listOf(
            InetAddress.getByName("9.9.9.9"),
            InetAddress.getByName("149.112.112.112")
        )
    )

    private val dynamicEntries = ConcurrentHashMap<String, List<InetAddress>>()

    /** 在 VPN establish() 之前呼叫，快取自訂伺服器 hostname → IP */
    fun addOverride(hostname: String, addresses: List<InetAddress>) {
        dynamicEntries[hostname] = addresses
    }

    override fun lookup(hostname: String): List<InetAddress> {
        return staticEntries[hostname]
            ?: dynamicEntries[hostname]
            ?: Dns.SYSTEM.lookup(hostname)
    }
}

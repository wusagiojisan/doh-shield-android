package com.wesleywei.dohshield.core.network

/**
 * DoH 伺服器定義
 * 預設使用公共伺服器，使用者可在設定頁輸入自訂 URL
 */
data class DohServerConfig(
    val id: String,
    val name: String,
    val url: String,
    val bootstrapIps: List<String> = emptyList() // 繞過 DNS 解析用的硬編碼 IP
)

object DohServers {
    val CLOUDFLARE = DohServerConfig(
        id = "cloudflare",
        name = "Cloudflare (1.1.1.1)",
        url = "https://cloudflare-dns.com/dns-query",
        bootstrapIps = listOf("1.1.1.1", "1.0.0.1")
    )
    val GOOGLE = DohServerConfig(
        id = "google",
        name = "Google (8.8.8.8)",
        url = "https://dns.google/dns-query",
        bootstrapIps = listOf("8.8.8.8", "8.8.4.4")
    )
    val QUAD9 = DohServerConfig(
        id = "quad9",
        name = "Quad9 (9.9.9.9)",
        url = "https://dns.quad9.net:5053/dns-query",
        bootstrapIps = listOf("9.9.9.9", "149.112.112.112")
    )
    val CUSTOM = DohServerConfig(
        id = "custom",
        name = "自訂伺服器",
        url = "" // 由使用者在設定頁填入
    )

    /** 顯示給使用者選擇的清單（不含 CUSTOM） */
    val presets = listOf(CLOUDFLARE, GOOGLE, QUAD9)

    /** 將伺服器 URL 轉換為顯示名稱（比對預設伺服器，否則取 hostname） */
    fun urlToDisplayName(url: String): String {
        if (url.isBlank()) return ""
        presets.find { it.url == url }?.let { return it.name }
        return try { java.net.URL(url).host } catch (_: Exception) { url }
    }
}

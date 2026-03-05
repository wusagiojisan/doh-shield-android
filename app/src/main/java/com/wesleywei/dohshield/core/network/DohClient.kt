package com.wesleywei.dohshield.core.network

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

/**
 * RFC 8484 DNS-over-HTTPS 客戶端
 * 使用 POST application/dns-message
 */
class DohClient(private val httpClient: OkHttpClient) {

    companion object {
        private val DNS_MESSAGE_MEDIA_TYPE = "application/dns-message".toMediaType()
    }

    /**
     * 向指定 DoH 伺服器查詢 DNS
     * @param serverUrl DoH 伺服器 URL
     * @param queryBytes raw DNS query bytes
     * @return raw DNS response bytes
     * @throws IOException 連線失敗或非 200 回應
     */
    @Throws(IOException::class)
    suspend fun query(serverUrl: String, queryBytes: ByteArray): ByteArray {
        val requestBody = queryBytes.toRequestBody(DNS_MESSAGE_MEDIA_TYPE)
        val request = Request.Builder()
            .url(serverUrl)
            .post(requestBody)
            .header("Accept", "application/dns-message")
            .build()

        return kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("DoH 回應錯誤: HTTP ${response.code}")
                }
                response.body?.bytes()
                    ?: throw IOException("DoH 回應 body 為空")
            }
        }
    }
}

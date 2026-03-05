package com.wesleywei.dohshield.vpn

import android.os.ParcelFileDescriptor
import com.wesleywei.dohshield.core.dns.DohResolver
import com.wesleywei.dohshield.core.dns.DnsPacketParser
import com.wesleywei.dohshield.core.packet.IpHeader
import com.wesleywei.dohshield.core.packet.PacketBuilder
import com.wesleywei.dohshield.core.packet.UdpHeader
import com.wesleywei.dohshield.core.util.Constants
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException

/**
 * VPN 引擎核心：TUN 讀寫迴圈
 * DNS 解析邏輯（含 retry/fallback）委派給 [DohResolver]
 */
class VpnEngine(
    private val tunFd: ParcelFileDescriptor,
    private val resolver: DohResolver
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var readJob: Job? = null

    private val inputStream = FileInputStream(tunFd.fileDescriptor)
    private val outputStream = FileOutputStream(tunFd.fileDescriptor)
    private val buffer = ByteArray(Constants.TUN_MTU)

    fun start() {
        readJob = scope.launch { runReadLoop() }
    }

    fun stop() {
        readJob?.cancel()
        scope.cancel()
        try { tunFd.close() } catch (_: IOException) {}
        readJob = null
    }

    private suspend fun runReadLoop() = withContext(Dispatchers.IO) {
        while (isActive) {
            val length = try {
                inputStream.read(buffer)
            } catch (_: IOException) {
                break  // TUN fd 已關閉，正常退出
            }
            if (length <= 0) continue
            val packet = buffer.copyOf(length)
            // 每個封包在獨立 coroutine 並行處理
            launch { processPacket(packet) }
        }
    }

    private suspend fun processPacket(packet: ByteArray) {
        val ipHeader = IpHeader.parse(packet) ?: return
        if (ipHeader.protocol != IpHeader.PROTOCOL_UDP) return

        val udpHeader = UdpHeader.parse(packet, ipHeader.headerLength) ?: return
        if (udpHeader.destPort != Constants.DNS_PORT) return

        val dnsQuery = DnsPacketParser.parseQuery(udpHeader.payload) ?: return

        val dnsResponse = resolver.resolve(dnsQuery, udpHeader.payload)
        val responseWithId = DnsPacketParser.replaceTransactionId(dnsResponse, dnsQuery.transactionId)
        val responsePacket = try {
            PacketBuilder.buildResponse(ipHeader, udpHeader, responseWithId)
        } catch (_: Exception) {
            return
        }
        writeToTun(responsePacket)
    }

    private fun writeToTun(packet: ByteArray) {
        try {
            outputStream.write(packet)
        } catch (_: IOException) {}
    }
}

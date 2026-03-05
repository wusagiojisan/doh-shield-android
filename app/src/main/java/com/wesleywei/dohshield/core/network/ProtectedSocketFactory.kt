package com.wesleywei.dohshield.core.network

import android.net.VpnService
import okhttp3.internal.platform.Platform
import java.io.IOException
import java.net.InetAddress
import java.net.Socket
import javax.net.SocketFactory

/**
 * 將 OkHttp socket 透過 VpnService.protect() 標記為受保護
 * 確保 DoH 查詢流量不會被 VPN TUN 介面攔截（備用方案）
 */
class ProtectedSocketFactory(
    private val vpnService: VpnService,
    private val delegate: SocketFactory = SocketFactory.getDefault()
) : SocketFactory() {

    override fun createSocket(): Socket = protect(delegate.createSocket())

    override fun createSocket(host: String?, port: Int): Socket =
        protect(delegate.createSocket(host, port))

    override fun createSocket(host: String?, port: Int, localHost: InetAddress?, localPort: Int): Socket =
        protect(delegate.createSocket(host, port, localHost, localPort))

    override fun createSocket(host: InetAddress?, port: Int): Socket =
        protect(delegate.createSocket(host, port))

    override fun createSocket(address: InetAddress?, port: Int, localAddress: InetAddress?, localPort: Int): Socket =
        protect(delegate.createSocket(address, port, localAddress, localPort))

    private fun protect(socket: Socket): Socket {
        if (!vpnService.protect(socket)) {
            throw IOException("無法保護 socket，VPN protect() 失敗")
        }
        return socket
    }
}

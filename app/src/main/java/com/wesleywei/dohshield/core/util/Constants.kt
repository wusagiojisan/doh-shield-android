package com.wesleywei.dohshield.core.util

object Constants {
    const val DNS_PORT = 53
    const val UDP_PROTOCOL = 17
    const val TUN_MTU = 1500
    const val VPN_ADDRESS = "10.0.0.1"           // TUN 介面地址
    const val VPN_DNS_SERVER = "10.0.0.2"         // DNS server 地址（不同於介面，OS 才會路由進 TUN）
    const val VPN_ROUTE = "10.0.0.0"              // /30 子網路，涵蓋 10.0.0.1~10.0.0.2
    const val VPN_ROUTE_PREFIX = 30               // /30 子網路遮罩
    const val VPN_ADDRESS_IPV6 = "fd00:1:fd00:1:fd00:1:fd00:1"
    const val VPN_DNS_SERVER_IPV6 = "fd00:1:fd00:1:fd00:1:fd00:2"  // IPv6 DNS server
    const val VPN_ROUTE_IPV6 = "fd00:1:fd00:1:fd00:1:fd00:0"       // IPv6 route
    const val VPN_ROUTE_PREFIX_IPV6 = 126         // /126 IPv6 子網路（同樣讓 DNS 不等於介面）
    const val NOTIFICATION_CHANNEL_ID = "doh_shield_vpn_v3"
    const val NOTIFICATION_ID = 1
    const val DNS_CACHE_MAX_SIZE = 500
    const val DOH_RETRY_DELAY_MS = 100L
}

# DOH Shield — Android

An Android app that encrypts all DNS queries using **DNS-over-HTTPS (DoH)**, implemented without relying on third-party DNS libraries. Built as a local VPN service that transparently intercepts and proxies DNS traffic at the packet level.

---

## Architecture

```
App (DNS Query, UDP port 53)
        │
        ▼
┌───────────────────┐
│  Android VPN TUN  │  ← VpnService creates virtual TUN interface
│  (10.0.0.1/30)    │     Routes all DNS traffic through the tunnel
└────────┬──────────┘
         │ raw IP packets
         ▼
┌───────────────────┐
│   VpnEngine.kt    │  ← Reads packets from TUN fd in a coroutine loop
│  (packet loop)    │
└────────┬──────────┘
         │ byte[]
         ▼
┌───────────────────────────────────────┐
│  IpHeader / UdpHeader / DnsPacketParser│  ← Manual RFC 1035 wire format parsing
│  (no dnsjava, no external DNS libs)   │     Supports name compression pointers
└────────┬──────────────────────────────┘
         │ DnsQuery(domain, type, txId)
         ▼
┌───────────────────────────────────────┐
│            DohResolver.kt             │
│  1. Cache hit  → replace TX ID, return│  ← LRU cache with TTL expiry
│  2. Primary DoH server               │  ← Circuit Breaker (Closed/Open/HalfOpen)
│  3. Retry (500ms delay)              │
│  4. Fallback DoH server              │
│  5. SERVFAIL response                │
└────────┬──────────────────────────────┘
         │ DNS response bytes
         ▼
┌───────────────────┐
│  PacketBuilder.kt │  ← Rebuilds IP/UDP packet: swap src↔dst, replace payload
│  ChecksumUtil.kt  │     Manually calculates IP/UDP checksums
└────────┬──────────┘
         │ raw response packet
         ▼
      TUN fd (write back to OS)
```

---

## Key Technical Challenges

### 1. DNS Wire Format — Hand-rolled Parser
Implemented a complete DNS packet parser (RFC 1035) from scratch, without any DNS library. Handles name compression pointers (0xC0 prefix), multiple record types (A, AAAA, CNAME, MX, etc.), and correctly extracts minimum TTL across all answer records.

### 2. Bootstrap DNS — Preventing DoH Loop
The DoH client (OkHttp) needs to resolve the DoH server hostname. If that DNS query also goes through the VPN tunnel, it causes infinite recursion. Solved by hardcoding bootstrap IPs for known DoH servers into OkHttp's `Dns` interface, bypassing the VPN for DoH connections.

### 3. VPN Routing — Interface vs. DNS Address
The TUN interface address and the DNS server address *must be different* (e.g., `10.0.0.1` vs `10.0.0.2`). If they match, the OS treats DNS packets as loopback and they never enter the TUN — resulting in 0ms NODATA responses. This is a non-obvious Android VPN pitfall.

### 4. Circuit Breaker
Implements the Circuit Breaker pattern with three states (Closed → Open → HalfOpen) to handle DoH server failures gracefully. When the primary server fails repeatedly, traffic is automatically routed to the fallback server without blocking the main query path.

### 5. LRU Cache with TTL
Custom LRU cache built with `LinkedHashMap` — no external cache library. Entries expire based on the minimum TTL extracted from DNS response records. Transaction ID is replaced on cache hits to match the current query's ID.

---

## Tech Stack

| Layer | Technology |
|---|---|
| Language | Kotlin 2.0 |
| UI | Jetpack Compose + Material 3 |
| DI | Hilt (KSP) |
| Database | Room (query logs) |
| Network | OkHttp 4 (DoH HTTP client) |
| Architecture | MVVM + Clean Architecture |
| VPN | Android VpnService API |
| Async | Kotlin Coroutines + Flow |

---

## Features

- 🔒 Encrypts all DNS traffic via DoH (RFC 8484)
- ⚡ LRU DNS cache with TTL-based expiry
- 🔄 Automatic fallback between DoH servers
- 📊 Per-query logging with response time tracking
- 🔍 Query log with domain search and record type filter
- ⚙️ Supports Cloudflare, Google, Quad9, or custom DoH URL

---

## Building

**Requirements:** JDK 17, Android Studio Hedgehog or later

```bash
# Clone the repo
git clone https://github.com/wusagiojisan/doh-shield-android.git

# Build debug APK (requires JDK 17)
./gradlew assembleDebug

# Run unit tests
./gradlew test
```

> **Note:** Requires JDK 17 and Android SDK. If Gradle can't find JDK 17, set `JAVA_HOME` in your environment or add `org.gradle.java.home=/path/to/jdk17` to `gradle.properties`.
>
> Android 8.0 (API 26) or higher is required. VPN permission is requested at runtime.

---

## Third-party Licenses

- [OkHttp](https://github.com/square/okhttp) — Apache 2.0
- [dnsjava](https://github.com/dnsjava/dnsjava) — BSD 2-Clause
- [Hilt](https://dagger.dev/hilt/) — Apache 2.0
- [Room](https://developer.android.com/jetpack/androidx/releases/room) — Apache 2.0

---

## License

MIT License — see [LICENSE](LICENSE)

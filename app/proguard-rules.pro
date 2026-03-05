# ============================================================
# dnsjava — 保留所有類別以確保 DNS 解析正常
# dnsjava 透過反射載入 Record 子類別，需要完整保留
# ============================================================
-keep class org.xbill.DNS.** { *; }
-keepnames class org.xbill.DNS.** { *; }
-dontwarn org.xbill.DNS.**

# ============================================================
# OkHttp + Okio
# ============================================================
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-keep class okhttp3.** { *; }
-keep interface okhttp3.** { *; }

# ============================================================
# Kotlin Coroutines
# ============================================================
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-dontwarn kotlinx.coroutines.**

# ============================================================
# Room
# ============================================================
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-dontwarn androidx.room.paging.**

# ============================================================
# Hilt / Dagger
# ============================================================
-keep class dagger.hilt.** { *; }
-keep class javax.inject.** { *; }
-keep @dagger.hilt.android.AndroidEntryPoint class * { *; }

# ============================================================
# DataStore
# ============================================================
-keep class androidx.datastore.** { *; }

# ============================================================
# VPN Service — 確保 Service 類別不被混淆
# ============================================================
-keep class com.wesleywei.dohshield.vpn.DohVpnService { *; }
-keep class com.wesleywei.dohshield.DOHShieldApplication { *; }
-keep class com.wesleywei.dohshield.MainActivity { *; }

# ============================================================
# SLF4J (dnsjava 相依)
# ============================================================
-dontwarn org.slf4j.impl.StaticLoggerBinder
-dontwarn java.net.spi.InetAddressResolverProvider
-dontwarn sun.net.spi.nameservice.NameServiceDescriptor

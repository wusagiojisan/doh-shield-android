package com.wesleywei.dohshield.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "dns_query_log")
data class DnsQueryLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val domain: String,
    val type: Int,          // A=1, AAAA=28, etc.
    val cached: Boolean,
    val responseTimeMs: Long = 0,
    val resolvedBy: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

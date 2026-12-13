package com.v2ray.ang.dto.entities

/**
 * Data that went through the proxy, in bytes.
 *
 * The totals keep growing across connections and app restarts until the user resets them;
 * the session values restart at every connect.
 */
data class TrafficUsage(
    val totalUp: Long,
    val totalDown: Long,
    val sinceMillis: Long,
    val sessionUp: Long,
    val sessionDown: Long,
) {
    val total: Long get() = totalUp + totalDown
    val session: Long get() = sessionUp + sessionDown
}

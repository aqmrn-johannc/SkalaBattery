package com.skalabattery.app.data

import kotlin.math.abs

/** A stretch of time where the phone stayed plugged in (or stayed on battery). */
data class Session(
    val start: Long,
    val end: Long,
    val fromLevel: Int,
    val toLevel: Int,
    val charging: Boolean,
    /** Charge that went in (+) or out (-) according to the battery's charge counter. */
    val mah: Int?,
    val maxTempC: Float,
    val samples: Int,
)

/** Real capacity worked out from one session: charge moved ÷ percent moved. */
data class CapEstimate(
    val t: Long,
    val mah: Int,
    val fromLevel: Int,
    val toLevel: Int,
    val charging: Boolean,
)

object Estimator {
    /** Longer gaps mean we might have missed a plug/unplug, so the session is split there. */
    private const val MAX_GAP_MS = 45 * 60 * 1000L
    /** Smaller swings are too noisy to measure capacity from. */
    const val MIN_LEVEL_SWING = 15

    fun sessions(samples: List<Sample>): List<Session> {
        val out = mutableListOf<Session>()
        var cur = mutableListOf<Sample>()

        fun flush() {
            if (cur.size >= 2) {
                val a = cur.first()
                val b = cur.last()
                val ca = a.counterUah
                val cb = b.counterUah
                val mah = if (ca != null && cb != null) ((cb - ca) / 1000).toInt() else null
                out += Session(a.t, b.t, a.level, b.level, a.charging, mah, cur.maxOf { it.tempC }, cur.size)
            }
            cur = mutableListOf()
        }

        for (s in samples.sortedBy { it.t }) {
            val last = cur.lastOrNull()
            if (last != null) {
                val split = s.charging != last.charging ||
                    s.t - last.t > MAX_GAP_MS ||
                    (s.charging && s.level < last.level - 1) ||
                    (!s.charging && s.level > last.level + 1)
                if (split) flush()
            }
            cur += s
        }
        flush()
        return out
    }

    fun estimates(sessions: List<Session>, designMah: Int?): List<CapEstimate> {
        val ref = designMah ?: 5000
        return sessions.mapNotNull { s ->
            val dl = s.toLevel - s.fromLevel
            val mah = s.mah ?: return@mapNotNull null
            if (abs(dl) < MIN_LEVEL_SWING) return@mapNotNull null
            // Charge must move the same way as the percentage.
            if ((dl > 0 && mah <= 0) || (dl < 0 && mah >= 0)) return@mapNotNull null
            val cap = abs(mah) * 100 / abs(dl)
            if (cap < ref * 0.3 || cap > ref * 1.3) null
            else CapEstimate(s.end, cap, s.fromLevel, s.toLevel, s.charging)
        }
    }

    /** Median of the most recent measurements: steadier than any single one. */
    fun typicalCapacity(est: List<CapEstimate>): Int? {
        val recent = est.sortedBy { it.t }.takeLast(8).map { it.mah }.sorted()
        return if (recent.isEmpty()) null else recent[recent.size / 2]
    }

    /** Average % lost per hour on battery over the last [days] days. */
    fun drainPerHour(sessions: List<Session>, days: Int = 7): Float? {
        val cutoff = System.currentTimeMillis() - days * 24L * 3600 * 1000
        val dis = sessions.filter { !it.charging && it.end >= cutoff && it.toLevel < it.fromLevel }
        val hours = dis.sumOf { it.end - it.start } / 3_600_000f
        if (hours < 1f) return null
        return dis.sumOf { it.fromLevel - it.toLevel } / hours
    }
}

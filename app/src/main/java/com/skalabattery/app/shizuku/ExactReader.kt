package com.skalabattery.app.shizuku

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Readings only available with Shizuku. Every field is null when the phone doesn't provide it. */
data class ExactInfo(
    /** State of health in %, straight from the phone's battery health service. */
    val sohPct: Int?,
    /** What the battery holds when full today, from the battery chip. */
    val fullMah: Int?,
    /** Original capacity according to the battery chip. */
    val designMah: Int?,
    val cycles: Int?,
    /** Capacity Android itself learned from full charges. */
    val learnedMah: Int?,
    val manufacturedMs: Long?,
    val firstUsedMs: Long?,
)

object ExactReader {
    // BatteryManager property ids (Android 14+).
    private const val PROP_MANUFACTURING_DATE = 7
    private const val PROP_FIRST_USAGE_DATE = 8
    private const val PROP_STATE_OF_HEALTH = 10

    suspend fun read(): ExactInfo? = withContext(Dispatchers.IO) {
        val sh = ShizukuBridge.shell() ?: return@withContext null
        val props = runCatching { sh.batteryProperties() }.getOrDefault("")
        val uevent = runCatching { sh.exec("cat /sys/class/power_supply/battery/uevent 2>/dev/null") }.getOrDefault("")
        val stats = runCatching {
            sh.exec("dumpsys batterystats 2>/dev/null | grep -iE 'learned battery capacity|estimated battery capacity' | head -10")
        }.getOrDefault("")
        parse(props, uevent, stats)
    }

    fun parse(props: String, uevent: String, stats: String): ExactInfo {
        val prop = Regex("""id=(\d+) rc=(-?\d+) long=(-?\d+)""").findAll(props)
            .filter { it.groupValues[2] == "0" }
            .associate { it.groupValues[1].toInt() to it.groupValues[3].toLong() }

        val ue = uevent.lines().mapNotNull { line ->
            val i = line.indexOf('=')
            if (i > 0) line.substring(0, i).trim() to line.substring(i + 1).trim() else null
        }.toMap()

        fun ueMah(key: String): Int? = ue[key]?.toLongOrNull()?.let { normMah(it) }

        val learned = Regex("""(?i)(last|max) learned battery capacity:\s*(\d+)""").find(stats)
            ?.groupValues?.get(2)?.toIntOrNull()?.takeIf { it in 500..20_000 }

        return ExactInfo(
            sohPct = prop[PROP_STATE_OF_HEALTH]?.toInt()?.takeIf { it in 1..120 },
            fullMah = ueMah("POWER_SUPPLY_CHARGE_FULL"),
            designMah = ueMah("POWER_SUPPLY_CHARGE_FULL_DESIGN"),
            cycles = ue["POWER_SUPPLY_CYCLE_COUNT"]?.toIntOrNull()?.takeIf { it >= 0 },
            learnedMah = learned,
            manufacturedMs = prop[PROP_MANUFACTURING_DATE]?.let { plausibleDate(it) },
            firstUsedMs = prop[PROP_FIRST_USAGE_DATE]?.let { plausibleDate(it) },
        )
    }

    /** Values are normally µAh; some phones use mAh. */
    private fun normMah(v: Long): Int? {
        val mah = if (v >= 100_000) v / 1000 else v
        return mah.toInt().takeIf { it in 500..20_000 }
    }

    /** Dates come as seconds since 1970 (sometimes milliseconds). Ignore nonsense. */
    private fun plausibleDate(v: Long): Long? {
        val ms = if (v > 100_000_000_000L) v else v * 1000
        val y2015 = 1_420_070_400_000L
        val y2040 = 2_208_988_800_000L
        return ms.takeIf { it in y2015..y2040 }
    }
}

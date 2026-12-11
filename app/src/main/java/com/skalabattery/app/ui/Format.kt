package com.skalabattery.app.ui

import android.os.BatteryManager
import com.skalabattery.app.data.LiveBattery
import com.skalabattery.app.shizuku.ExactInfo
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

fun fmtMah(v: Int?): String = v?.let { String.format(Locale.US, "%,d mAh", it) } ?: "—"

fun fmtDuration(ms: Long): String {
    val m = ms / 60_000
    return if (m >= 60) "${m / 60}h ${String.format(Locale.US, "%02d", m % 60)}m" else "${m}m"
}

fun fmtDate(ms: Long): String = SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(ms))

fun fmtDateTime(ms: Long): String = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(ms))

fun plugText(plugged: Int): String = when (plugged) {
    BatteryManager.BATTERY_PLUGGED_AC -> "Charger"
    BatteryManager.BATTERY_PLUGGED_USB -> "USB"
    BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless"
    8 -> "Dock"
    else -> "Not plugged in"
}

fun statusText(b: LiveBattery): String = when (b.status) {
    BatteryManager.BATTERY_STATUS_CHARGING -> "Charging · ${plugText(b.plugged)}"
    BatteryManager.BATTERY_STATUS_FULL -> "Full"
    BatteryManager.BATTERY_STATUS_DISCHARGING, BatteryManager.BATTERY_STATUS_NOT_CHARGING ->
        if (b.isPlugged) "Plugged in, not charging" else "On battery"
    else -> "Unknown"
}

fun healthStatusText(h: Int): String = when (h) {
    BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
    BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheating"
    BatteryManager.BATTERY_HEALTH_DEAD -> "Dead"
    BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over voltage"
    BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE -> "Failure"
    BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
    else -> "Unknown"
}

fun fmtCurrent(b: LiveBattery): Pair<String, String?> {
    val c = b.currentMa ?: return "—" to null
    val dir = when {
        b.isCharging -> "into battery"
        b.isPlugged && b.status == BatteryManager.BATTERY_STATUS_FULL -> null
        else -> "out of battery"
    }
    return String.format(Locale.US, "%,d mA", abs(c)) to dir
}

/** The best health figure available, and where it came from. */
data class HealthResult(
    val pct: Int?,
    val nowMah: Int?,
    val designMah: Int?,
    val source: String?,
    val measured: Boolean,
)

fun computeHealth(exact: ExactInfo?, designMah: Int?, estimateMah: Int?, estimateCount: Int): HealthResult {
    fun pct(now: Int, design: Int) = (now * 100 / design).coerceIn(1, 120)

    exact?.sohPct?.let { soh ->
        return HealthResult(soh, designMah?.let { it * soh / 100 }, designMah, "Measured · phone's battery health service", true)
    }
    val full = exact?.fullMah
    val chipDesign = exact?.designMah ?: designMah
    if (full != null && chipDesign != null) {
        return HealthResult(pct(full, chipDesign), full, chipDesign, "Measured · battery chip", true)
    }
    val learned = exact?.learnedMah
    if (learned != null && designMah != null) {
        return HealthResult(pct(learned, designMah), learned, designMah, "Measured · Android's learned capacity", true)
    }
    if (estimateMah != null && designMah != null) {
        val n = if (estimateCount == 1) "1 measurement" else "$estimateCount measurements"
        return HealthResult(pct(estimateMah, designMah), estimateMah, designMah, "Estimated · $n", false)
    }
    return HealthResult(null, null, designMah, null, false)
}

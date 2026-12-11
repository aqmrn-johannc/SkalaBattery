package com.skalabattery.app.data

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import kotlin.math.abs

/** One live reading of everything a normal app can see about the battery. */
data class LiveBattery(
    val level: Int,
    val status: Int,
    val plugged: Int,
    val health: Int,
    val tempC: Float,
    val voltageMv: Int,
    val technology: String?,
    /** Android 14+ exposes the cycle count to apps. Null when the phone doesn't report it. */
    val cycleCount: Int?,
    /** Signed as the phone reports it (positive normally means "into the battery"). */
    val currentMa: Int?,
    val avgCurrentMa: Int?,
    /** Charge currently in the battery, in µAh. */
    val counterUah: Long?,
    val chargeTimeRemainingMs: Long?,
) {
    val isPlugged: Boolean get() = plugged != 0
    val isCharging: Boolean get() = status == BatteryManager.BATTERY_STATUS_CHARGING
    val powerW: Float?
        get() = currentMa?.let { abs(it) * voltageMv / 1_000_000f }
}

object BatteryReader {
    /** Hidden-until-API-34 extra; readable by every app on Android 14 and newer. */
    const val EXTRA_CYCLE_COUNT = "android.os.extra.CYCLE_COUNT"

    fun stickyIntent(ctx: Context): Intent? =
        ctx.applicationContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))

    fun read(ctx: Context, intent: Intent? = stickyIntent(ctx)): LiveBattery {
        val bm = ctx.getSystemService(BatteryManager::class.java)
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val rawLevel = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val level = if (rawLevel >= 0 && scale > 0) rawLevel * 100 / scale
        else bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)

        return LiveBattery(
            level = level.coerceIn(0, 100),
            status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
                ?: BatteryManager.BATTERY_STATUS_UNKNOWN,
            plugged = intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0,
            health = intent?.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN)
                ?: BatteryManager.BATTERY_HEALTH_UNKNOWN,
            tempC = (intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f,
            voltageMv = intent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0,
            technology = intent?.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY),
            cycleCount = intent?.getIntExtra(EXTRA_CYCLE_COUNT, -1)?.takeIf { it >= 0 },
            currentMa = normCurrent(bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)),
            avgCurrentMa = normCurrent(bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_AVERAGE)),
            counterUah = normCounter(bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)),
            chargeTimeRemainingMs = bm.computeChargeTimeRemaining().takeIf { it > 0 },
        )
    }

    /** Android says µA, but some phones report mA. Anything this small must already be mA. */
    private fun normCurrent(raw: Int): Int? = when {
        raw == Int.MIN_VALUE || raw == 0 -> null
        abs(raw) > 20_000 -> raw / 1000
        else -> raw
    }

    /** Android says µAh, but some phones report mAh. */
    private fun normCounter(raw: Int): Long? = when {
        raw == Int.MIN_VALUE || raw <= 0 -> null
        raw < 100_000 -> raw * 1000L
        else -> raw.toLong()
    }
}

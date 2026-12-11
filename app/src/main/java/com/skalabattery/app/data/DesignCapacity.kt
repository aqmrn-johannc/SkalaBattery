package com.skalabattery.app.data

import android.content.Context
import org.lsposed.hiddenapibypass.HiddenApiBypass

/** The battery's original (design) capacity, as the phone's power profile states it. */
object DesignCapacity {
    fun fromSystem(ctx: Context): Int? = try {
        runCatching { HiddenApiBypass.addHiddenApiExemptions("") }
        val cls = Class.forName("com.android.internal.os.PowerProfile")
        val profile = cls.getConstructor(Context::class.java).newInstance(ctx)
        val mah = cls.getMethod("getBatteryCapacity").invoke(profile) as Double
        mah.toInt().takeIf { it in 500..20_000 }
    } catch (e: Throwable) {
        null
    }
}

/** Small settings store. */
object Prefs {
    private fun sp(ctx: Context) = ctx.getSharedPreferences("settings", Context.MODE_PRIVATE)

    fun designOverride(ctx: Context): Int? =
        sp(ctx).getInt("design_override", 0).takeIf { it > 0 }

    fun setDesignOverride(ctx: Context, mah: Int?) {
        sp(ctx).edit().putInt("design_override", mah ?: 0).apply()
    }
}

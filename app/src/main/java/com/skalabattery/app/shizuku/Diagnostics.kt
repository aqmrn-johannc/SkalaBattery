package com.skalabattery.app.shizuku

import android.content.Context
import android.os.BatteryManager
import android.os.Build
import com.skalabattery.app.BuildConfig
import com.skalabattery.app.data.BatteryReader
import com.skalabattery.app.data.DesignCapacity
import com.skalabattery.app.data.Estimator
import com.skalabattery.app.data.SampleStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Builds a plain-text report of everything the phone reveals about its battery, both to a
 * normal app and (with Shizuku) at shell level. Only battery/system details: no personal data.
 */
object Diagnostics {

    private val CANDIDATE_FILES = listOf(
        "capacity", "status", "health", "cycle_count", "charge_full", "charge_full_design",
        "charge_counter", "current_now", "voltage_now", "temp", "technology", "uevent",
    ).map { "/sys/class/power_supply/battery/$it" }

    private val SHELL_COMMANDS = listOf(
        "id" to "id",
        "system properties" to
            "getprop | grep -iE 'ro.product.(model|device|name|marketname)|ro.build.(display.id|version.release|version.sdk|version.incremental)|ro.board.platform|ro.hardware|ro.os|tran|xos' | head -60",
        "dumpsys battery" to "dumpsys battery",
        "power_supply list" to "ls -l /sys/class/power_supply/ 2>&1",
        "power_supply uevents" to
            "for d in /sys/class/power_supply/*; do echo \"## \$d\"; cat \"\$d/uevent\" 2>&1; done",
        "battery folder" to "ls -l /sys/class/power_supply/battery/ 2>&1",
        "battery folder values" to
            "for f in /sys/class/power_supply/battery/*; do if [ -f \"\$f\" ]; then printf '%s=' \"\${f##*/}\"; timeout 2 head -c 120 \"\$f\" 2>&1 | tr '\\n' ' '; echo; fi; done",
        "batterystats capacity lines" to
            "dumpsys batterystats 2>/dev/null | grep -iE 'capacity|learned|cycle' | head -40",
        "health HAL" to "dumpsys android.hardware.health.IHealth/default 2>&1 | head -80",
        "other battery nodes" to
            "ls /sys/devices/platform/ 2>/dev/null | grep -iE 'batt|charger|gauge|bms'; ls -d /proc/mtk_battery_cmd 2>&1",
        "selinux" to "getenforce",
    )

    suspend fun run(ctx: Context): String = withContext(Dispatchers.IO) {
        val sb = StringBuilder()
        fun section(title: String) {
            sb.append("\n===== ").append(title).append(" =====\n")
        }

        val now = SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US).format(Date())
        sb.append("SkalaBattery diagnostics v").append(BuildConfig.VERSION_NAME).append('\n')
        sb.append("Time: ").append(now).append('\n')

        section("Device")
        sb.append("Manufacturer: ${Build.MANUFACTURER}\nBrand: ${Build.BRAND}\nModel: ${Build.MODEL}\n")
        sb.append("Device: ${Build.DEVICE}\nAndroid: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})\n")
        sb.append("Build: ${Build.DISPLAY}\nHardware: ${Build.HARDWARE}\n")
        if (Build.VERSION.SDK_INT >= 31) sb.append("SoC: ${Build.SOC_MANUFACTURER} ${Build.SOC_MODEL}\n")

        section("Battery broadcast (normal app)")
        val intent = BatteryReader.stickyIntent(ctx)
        val extras = intent?.extras
        if (extras == null) sb.append("no battery broadcast\n")
        else extras.keySet().sorted().forEach { key ->
            @Suppress("DEPRECATION")
            sb.append(key).append(" = ").append(extras.get(key)).append('\n')
        }

        section("BatteryManager properties (normal app)")
        val bm = ctx.getSystemService(BatteryManager::class.java)
        for (id in 1..12) {
            val l = runCatching { bm.getLongProperty(id).toString() }.getOrElse { "error ${it.javaClass.simpleName}" }
            val i = runCatching { bm.getIntProperty(id).toString() }.getOrElse { "error ${it.javaClass.simpleName}" }
            sb.append("id=").append(id).append(" long=").append(l).append(" int=").append(i).append('\n')
        }
        sb.append("computeChargeTimeRemaining=").append(bm.computeChargeTimeRemaining()).append('\n')
        sb.append("isCharging=").append(bm.isCharging).append('\n')
        sb.append("PowerProfile design capacity=").append(DesignCapacity.fromSystem(ctx) ?: "unavailable").append('\n')

        section("Battery files (normal app)")
        sb.append("list /sys/class/power_supply: ")
            .append(runCatching { File("/sys/class/power_supply").list()?.joinToString() ?: "denied" }
                .getOrElse { "error ${it.javaClass.simpleName}" })
            .append('\n')
        CANDIDATE_FILES.forEach { path ->
            sb.append(path.substringAfterLast('/')).append(": ").append(readSmall(path)).append('\n')
        }

        section("Shizuku")
        ShizukuBridge.refresh()
        sb.append("State: ").append(ShizukuBridge.state.value).append('\n')
        val sh = ShizukuBridge.shell()
        if (sh == null) {
            sb.append("Shizuku not available, so shell-level readings were skipped.\n")
        } else {
            for ((title, cmd) in SHELL_COMMANDS) {
                section("shell: $title")
                sb.append(runCatching { sh.exec(cmd) }.getOrElse { "error $it" }.take(40_000).trimEnd()).append('\n')
            }
            section("shell: health service properties")
            sb.append(runCatching { sh.batteryProperties() }.getOrElse { "error $it" })
        }

        section("SkalaBattery history")
        val samples = SampleStore.all(ctx)
        val sessions = Estimator.sessions(samples)
        val est = Estimator.estimates(sessions, DesignCapacity.fromSystem(ctx))
        sb.append("samples=").append(samples.size).append(" sessions=").append(sessions.size)
            .append(" estimates=").append(est.size).append('\n')
        est.takeLast(10).forEach {
            sb.append("  ").append(it.fromLevel).append("%->").append(it.toLevel).append("% = ")
                .append(it.mah).append(" mAh\n")
        }
        samples.lastOrNull()?.let {
            sb.append("last sample: level=${it.level} counterUah=${it.counterUah} currentMa=${it.currentMa}\n")
        }

        sb.toString()
    }

    private fun readSmall(path: String): String {
        val f = File(path)
        return try {
            if (!f.exists()) "missing"
            else f.readText().take(300).replace('\n', ' ').trim().ifEmpty { "(empty)" }
        } catch (e: Throwable) {
            "unreadable (${e.javaClass.simpleName})"
        }
    }
}

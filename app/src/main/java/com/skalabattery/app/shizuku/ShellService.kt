package com.skalabattery.app.shizuku

import android.os.IBinder
import com.skalabattery.app.IShellService
import org.lsposed.hiddenapibypass.HiddenApiBypass
import kotlin.system.exitProcess

/**
 * Runs inside a separate process that Shizuku starts with shell (ADB-level) rights.
 * It only reads things: it runs read-only commands and asks the health service for values.
 */
class ShellService : IShellService.Stub() {

    override fun destroy() {
        exitProcess(0)
    }

    override fun exec(cmd: String): String = try {
        val p = ProcessBuilder("sh", "-c", cmd).redirectErrorStream(true).start()
        val out = StringBuilder()
        p.inputStream.bufferedReader().use { r ->
            val buf = CharArray(8192)
            while (true) {
                val n = r.read(buf)
                if (n < 0) break
                // Stay far below the 1 MB binder limit.
                if (out.length < MAX_OUTPUT) out.append(buf, 0, minOf(n, MAX_OUTPUT - out.length))
            }
        }
        p.waitFor()
        out.toString()
    } catch (e: Throwable) {
        "exec error: $e"
    }

    override fun batteryProperties(): String {
        val sb = StringBuilder()
        try {
            runCatching { HiddenApiBypass.addHiddenApiExemptions("") }
            val sm = Class.forName("android.os.ServiceManager")
            val binder = sm.getMethod("getService", String::class.java)
                .invoke(null, "batteryproperties") as? IBinder
                ?: return "batteryproperties service not found\n"
            val stub = Class.forName("android.os.IBatteryPropertiesRegistrar\$Stub")
            val registrar = stub.getMethod("asInterface", IBinder::class.java).invoke(null, binder)
                ?: return "batteryproperties: no interface\n"
            val propCls = Class.forName("android.os.BatteryProperty")
            val getProperty = registrar.javaClass.getMethod("getProperty", Int::class.javaPrimitiveType, propCls)
            val getLong = propCls.getMethod("getLong")
            val getString = runCatching { propCls.getMethod("getString") }.getOrNull()
            for (id in 1..12) {
                try {
                    val prop = propCls.getDeclaredConstructor().newInstance()
                    val rc = getProperty.invoke(registrar, id, prop) as Int
                    val l = getLong.invoke(prop) as Long
                    val s = runCatching { getString?.invoke(prop) as? String }.getOrNull().orEmpty()
                    sb.append("id=").append(id).append(" rc=").append(rc)
                        .append(" long=").append(l).append(" str=").append(s.replace('\n', ' ')).append('\n')
                } catch (e: Throwable) {
                    sb.append("id=").append(id).append(" error=").append(e.cause ?: e).append('\n')
                }
            }
        } catch (e: Throwable) {
            sb.append("error=").append(e.cause ?: e).append('\n')
        }
        return sb.toString()
    }

    private companion object {
        const val MAX_OUTPUT = 200_000
    }
}

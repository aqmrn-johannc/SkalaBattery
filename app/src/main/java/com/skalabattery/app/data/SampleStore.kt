package com.skalabattery.app.data

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

/** A battery reading saved to history. */
@Serializable
data class Sample(
    val t: Long,
    val level: Int,
    val plugged: Int,
    val status: Int,
    val counterUah: Long? = null,
    val currentMa: Int? = null,
    val tempC: Float = 0f,
    val voltageMv: Int = 0,
) {
    val charging: Boolean get() = plugged != 0
}

/** History is one JSON line per sample in the app's private storage. Nothing leaves the phone. */
object SampleStore {
    private const val KEEP_DAYS = 120L
    private val json = Json { ignoreUnknownKeys = true }

    private fun file(ctx: Context) = File(ctx.filesDir, "samples.jsonl")

    @Synchronized
    fun record(ctx: Context, b: LiveBattery) {
        val s = Sample(
            t = System.currentTimeMillis(),
            level = b.level,
            plugged = b.plugged,
            status = b.status,
            counterUah = b.counterUah,
            currentMa = b.currentMa,
            tempC = b.tempC,
            voltageMv = b.voltageMv,
        )
        val f = file(ctx)
        f.appendText(json.encodeToString(Sample.serializer(), s) + "\n")
        if (f.length() > 3_000_000) prune(ctx)
    }

    @Synchronized
    fun all(ctx: Context): List<Sample> {
        val f = file(ctx)
        if (!f.exists()) return emptyList()
        return f.readLines().mapNotNull { line ->
            if (line.isBlank()) null
            else runCatching { json.decodeFromString(Sample.serializer(), line) }.getOrNull()
        }
    }

    private fun prune(ctx: Context) {
        val cutoff = System.currentTimeMillis() - KEEP_DAYS * 24 * 3600 * 1000
        val keep = all(ctx).filter { it.t >= cutoff }
        file(ctx).writeText(keep.joinToString("") { json.encodeToString(Sample.serializer(), it) + "\n" })
    }
}

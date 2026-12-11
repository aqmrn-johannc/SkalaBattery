package com.skalabattery.app.ui

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skalabattery.app.MainViewModel
import com.skalabattery.app.shizuku.ShizukuBridge
import com.skalabattery.app.shizuku.ShizukuState

@Composable
fun ToolsScreen(vm: MainViewModel) {
    val ctx = LocalContext.current
    val shizuku by vm.shizuku.collectAsStateWithLifecycle()
    val exactLoading by vm.exactLoading.collectAsStateWithLifecycle()
    val report by vm.diagReport.collectAsStateWithLifecycle()
    val diagRunning by vm.diagRunning.collectAsStateWithLifecycle()
    val override by vm.designOverride.collectAsStateWithLifecycle()

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ScreenTitle("To", "ols")

        // Shizuku
        SectionCard("Exact readings (Shizuku)") {
            val (label, color) = when (shizuku) {
                ShizukuState.READY -> "Connected" to GoodGreen
                ShizukuState.NO_PERMISSION -> "Waiting for your permission" to Accent
                ShizukuState.NOT_RUNNING -> "Shizuku is installed but not started" to Accent
                ShizukuState.NOT_INSTALLED -> "Shizuku is not installed" to TextDim
            }
            Pill(label, color)
            Spacer(Modifier.height(12.dp))
            BodyText(
                "Android hides the exact battery figures from normal apps. Shizuku is a free app that lets " +
                    "SkalaBattery read them without rooting the phone. SkalaBattery only reads, it never changes settings.",
            )
            Spacer(Modifier.height(12.dp))
            when (shizuku) {
                ShizukuState.NOT_INSTALLED -> PrimaryButton("Get Shizuku", { ShizukuBridge.openStore(ctx) })
                ShizukuState.NOT_RUNNING -> PrimaryButton("Open Shizuku", { ShizukuBridge.openShizuku(ctx) })
                ShizukuState.NO_PERMISSION -> PrimaryButton("Allow access", { ShizukuBridge.requestPermission() })
                ShizukuState.READY -> Row(verticalAlignment = Alignment.CenterVertically) {
                    SecondaryButton("Refresh readings", { vm.refreshExact() }, enabled = !exactLoading)
                    if (exactLoading) {
                        Spacer(Modifier.width(12.dp))
                        CircularProgressIndicator(Modifier.size(22.dp), color = Accent, strokeWidth = 2.dp)
                    }
                }
            }
            if (shizuku != ShizukuState.READY) {
                Spacer(Modifier.height(16.dp))
                Text("How to set it up (once)", color = TextHi, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                SETUP_STEPS.forEachIndexed { i, step -> Step(i + 1, step) }
                Spacer(Modifier.height(6.dp))
                BodyText("After the phone restarts: open Shizuku and tap Start again (Wi-Fi needed).", TextHi)
            }
        }

        // Battery saver
        SectionCard("Keep SkalaBattery measuring") {
            val ignoring = isIgnoringBatteryOptimizations(ctx)
            Pill(if (ignoring) "Allowed to run in background" else "May be stopped by battery saver", if (ignoring) GoodGreen else Accent)
            Spacer(Modifier.height(10.dp))
            BodyText(
                "SkalaBattery saves a small reading every 15 minutes to build history and measure capacity. " +
                    "XOS can block that to save battery.",
            )
            if (!ignoring) {
                Spacer(Modifier.height(10.dp))
                PrimaryButton("Allow background", { requestIgnoreBatteryOptimizations(ctx) })
            }
            Spacer(Modifier.height(8.dp))
            BodyText("If readings still stop, also allow Auto-start for SkalaBattery in the phone's app settings.")
        }

        // Design capacity
        SectionCard("Original capacity") {
            InfoRow("Reported by the phone", fmtMah(vm.systemDesign))
            var text by remember(override) { mutableStateOf(override?.toString() ?: "") }
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = text,
                onValueChange = { v -> text = v.filter { it.isDigit() }.take(5) },
                label = { Text("Use a different value (mAh)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Accent,
                    unfocusedBorderColor = Raised,
                    focusedLabelColor = Accent,
                    cursorColor = Accent,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PrimaryButton("Save", { vm.setDesignOverride(text.toIntOrNull()?.takeIf { it in 500..20_000 }) })
                if (override != null) SecondaryButton("Reset", { vm.setDesignOverride(null) })
            }
        }

        // Diagnostics
        SectionCard("Diagnostics") {
            BodyText(
                "Checks what this phone reveals about its battery and makes a text report to send to the " +
                    "developer. It only contains battery and system details, no personal data.",
            )
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                PrimaryButton(if (report == null) "Run diagnostics" else "Run again", { vm.runDiagnostics() }, enabled = !diagRunning)
                if (diagRunning) {
                    Spacer(Modifier.width(12.dp))
                    CircularProgressIndicator(Modifier.size(22.dp), color = Accent, strokeWidth = 2.dp)
                }
            }
            report?.let { r ->
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PrimaryButton("Share report", { shareText(ctx, r) })
                    SecondaryButton("Copy", { copyText(ctx, r) })
                }
                Spacer(Modifier.height(12.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Bg)
                        .verticalScroll(rememberScrollState())
                        .horizontalScroll(rememberScrollState())
                        .padding(10.dp),
                ) {
                    Text(r, color = TextDim, fontSize = 11.sp, fontFamily = FontFamily.Monospace, lineHeight = 14.sp)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

private val SETUP_STEPS = listOf(
    "Install Shizuku from the Play Store (button above).",
    "Turn on Developer options: Settings → About phone → tap \"Build number\" 7 times.",
    "Connect to Wi-Fi. In Settings → System → Developer options, turn on \"Wireless debugging\".",
    "Open Shizuku → \"Start via Wireless debugging\" → \"Pairing\". Then go back to Developer options → Wireless debugging → \"Pair device with pairing code\" and type the code into Shizuku's notification.",
    "In Shizuku, tap \"Start\".",
    "Come back here and tap \"Allow access\".",
)

@Composable
private fun Step(n: Int, text: String) {
    Row(Modifier.padding(vertical = 4.dp)) {
        Text("$n.", color = Accent, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(22.dp))
        BodyText(text, TextHi)
    }
}

private fun isIgnoringBatteryOptimizations(ctx: Context): Boolean =
    ctx.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(ctx.packageName)

@SuppressLint("BatteryLife")
private fun requestIgnoreBatteryOptimizations(ctx: Context) {
    val direct = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${ctx.packageName}"))
    try {
        ctx.startActivity(direct)
    } catch (e: Exception) {
        runCatching { ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
    }
}

private fun shareText(ctx: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "SkalaBattery diagnostics")
        putExtra(Intent.EXTRA_TEXT, text)
    }
    ctx.startActivity(Intent.createChooser(send, "Share report"))
}

private fun copyText(ctx: Context, text: String) {
    ctx.getSystemService(ClipboardManager::class.java)
        .setPrimaryClip(ClipData.newPlainText("SkalaBattery diagnostics", text))
    Toast.makeText(ctx, "Report copied", Toast.LENGTH_SHORT).show()
}

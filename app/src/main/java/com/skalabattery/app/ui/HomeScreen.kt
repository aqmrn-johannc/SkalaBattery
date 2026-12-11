package com.skalabattery.app.ui

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skalabattery.app.MainViewModel
import com.skalabattery.app.data.Estimator
import com.skalabattery.app.shizuku.ShizukuState
import java.util.Locale

@Composable
fun HomeScreen(vm: MainViewModel, onOpenTools: () -> Unit) {
    val b by vm.live.collectAsStateWithLifecycle()
    val exact by vm.exact.collectAsStateWithLifecycle()
    val samples by vm.samples.collectAsStateWithLifecycle()
    val shizuku by vm.shizuku.collectAsStateWithLifecycle()
    val override by vm.designOverride.collectAsStateWithLifecycle()

    val design = override ?: exact?.designMah ?: vm.systemDesign
    val estimates = remember(samples, design) { Estimator.estimates(Estimator.sessions(samples), design) }
    val health = computeHealth(exact, design, Estimator.typicalCapacity(estimates), estimates.size)
    val cycles = b.cycleCount ?: exact?.cycles

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ScreenTitle("Skala", "Battery", "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}")

        // Health
        SectionCard("Battery health") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                HealthRing(health.pct, healthColor(health.pct))
                Spacer(Modifier.width(18.dp))
                Column(Modifier.weight(1f)) {
                    Text("Holds now", color = TextDim, fontSize = 13.sp)
                    Text(fmtMah(health.nowMah), color = TextHi, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text("When new", color = TextDim, fontSize = 13.sp)
                    Text(fmtMah(health.designMah), color = TextHi, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text("Charge cycles", color = TextDim, fontSize = 13.sp)
                    Text(cycles?.toString() ?: "—", color = TextHi, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(12.dp))
            if (health.source != null) {
                Pill(health.source, if (health.measured) GoodGreen else Accent)
            } else {
                BodyText(
                    if (shizuku == ShizukuState.READY)
                        "The phone didn't report its health directly. SkalaBattery will measure it from your " +
                            "charging: once the level moves ${Estimator.MIN_LEVEL_SWING}% or more while it watches, " +
                            "the first result appears."
                    else
                        "Set up Shizuku in Tools for the phone's own readings. Meanwhile SkalaBattery measures " +
                            "capacity from normal charging (needs a ${Estimator.MIN_LEVEL_SWING}% level change).",
                )
                if (shizuku != ShizukuState.READY) {
                    Spacer(Modifier.height(10.dp))
                    PrimaryButton("Set up exact readings", onOpenTools)
                }
            }
        }

        // Live
        SectionCard("Right now") {
            Row(verticalAlignment = Alignment.Bottom) {
                Text("${b.level}%", color = Accent, fontSize = 52.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.padding(bottom = 10.dp)) {
                    Text(statusText(b), color = TextHi, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    b.chargeTimeRemainingMs?.let {
                        Text("Full in ${fmtDuration(it)}", color = TextDim, fontSize = 13.sp)
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            val (current, dir) = fmtCurrent(b)
            TileRow {
                StatTile("Current", current, Modifier.weight(1f), dir)
                StatTile(
                    "Power",
                    b.powerW?.let { String.format(Locale.US, "%.2f W", it) } ?: "—",
                    Modifier.weight(1f),
                )
            }
            TileRow {
                StatTile("Voltage", String.format(Locale.US, "%.3f V", b.voltageMv / 1000f), Modifier.weight(1f))
                StatTile("Temperature", String.format(Locale.US, "%.1f °C", b.tempC), Modifier.weight(1f))
            }
            TileRow {
                StatTile(
                    "Charge in battery",
                    b.counterUah?.let { fmtMah((it / 1000).toInt()) } ?: "—",
                    Modifier.weight(1f),
                )
                StatTile(
                    "Average current",
                    b.avgCurrentMa?.let { String.format(Locale.US, "%,d mA", kotlin.math.abs(it)) } ?: "—",
                    Modifier.weight(1f),
                )
            }
        }

        // Info
        SectionCard("Battery info") {
            InfoRow("Status", healthStatusText(b.health), if (b.health == 2) GoodGreen else BadRed)
            InfoRow("Type", b.technology ?: "—")
            InfoRow("Plugged into", plugText(b.plugged))
            exact?.manufacturedMs?.let { InfoRow("Manufactured", fmtDate(it)) }
            exact?.firstUsedMs?.let { InfoRow("First used", fmtDate(it)) }
            InfoRow("Android", "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            InfoRow(
                "Exact readings",
                when (shizuku) {
                    ShizukuState.READY -> "On (Shizuku)"
                    ShizukuState.NO_PERMISSION -> "Needs permission"
                    ShizukuState.NOT_RUNNING -> "Shizuku not running"
                    ShizukuState.NOT_INSTALLED -> "Off"
                },
                if (shizuku == ShizukuState.READY) GoodGreen else TextDim,
            )
        }
        Spacer(Modifier.fillMaxWidth().height(8.dp))
    }
}

package com.skalabattery.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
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
import java.util.Locale

@Composable
fun HistoryScreen(vm: MainViewModel) {
    val samples by vm.samples.collectAsStateWithLifecycle()
    val exact by vm.exact.collectAsStateWithLifecycle()
    val override by vm.designOverride.collectAsStateWithLifecycle()
    val design = override ?: exact?.designMah ?: vm.systemDesign

    val sessions = remember(samples) { Estimator.sessions(samples) }
    val estimates = remember(sessions, design) { Estimator.estimates(sessions, design) }
    val typical = Estimator.typicalCapacity(estimates)
    val drain = remember(sessions) { Estimator.drainPerHour(sessions) }
    val charges = remember(sessions) {
        sessions.filter { it.charging && it.toLevel > it.fromLevel }.sortedByDescending { it.start }.take(25)
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ScreenTitle("His", "tory", "Saved on this phone only")

        SectionCard("Capacity measurements") {
            if (estimates.isEmpty()) {
                BodyText(
                    "None yet. SkalaBattery measures capacity whenever the battery level moves " +
                        "${Estimator.MIN_LEVEL_SWING}% or more in one go, charging or not. Just use the phone normally.",
                )
            } else {
                InfoRow("Typical (recent)", fmtMah(typical), Accent)
                design?.let { d -> typical?.let { InfoRow("Of original", "${it * 100 / d}%", healthColor(it * 100 / d)) } }
                Spacer(Modifier.height(6.dp))
                HorizontalDivider(color = Raised)
                estimates.sortedByDescending { it.t }.take(15).forEach { e ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(fmtDateTime(e.t), color = TextHi, fontSize = 14.sp)
                            Text(
                                "${e.fromLevel}% → ${e.toLevel}% · ${if (e.charging) "charging" else "on battery"}",
                                color = TextDim,
                                fontSize = 12.sp,
                            )
                        }
                        Text(fmtMah(e.mah), color = TextHi, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        SectionCard("Charging sessions") {
            if (charges.isEmpty()) {
                BodyText("No charges recorded yet.")
            } else {
                charges.forEachIndexed { i, s ->
                    if (i > 0) HorizontalDivider(color = Raised)
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(fmtDateTime(s.start), color = TextHi, fontSize = 14.sp)
                            Text(
                                "${s.fromLevel}% → ${s.toLevel}% in ${fmtDuration(s.end - s.start)} · up to " +
                                    String.format(Locale.US, "%.0f °C", s.maxTempC),
                                color = TextDim,
                                fontSize = 12.sp,
                            )
                        }
                        Text(
                            s.mah?.let { "+" + fmtMah(it) } ?: "—",
                            color = TextHi,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }

        SectionCard("Battery drain") {
            InfoRow(
                "Average on battery (7 days)",
                drain?.let { String.format(Locale.US, "%.1f%% / hour", it) } ?: "Not enough data",
            )
            InfoRow("Readings saved", samples.size.toString())
            Spacer(Modifier.height(4.dp))
            BodyText("SkalaBattery saves a reading about every 15 minutes, plus whenever the app is open.")
        }
        Spacer(Modifier.height(8.dp))
    }
}

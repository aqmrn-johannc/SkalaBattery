package com.skalabattery.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.skalabattery.app.data.BatteryReader
import com.skalabattery.app.data.DesignCapacity
import com.skalabattery.app.data.LiveBattery
import com.skalabattery.app.data.Prefs
import com.skalabattery.app.data.Sample
import com.skalabattery.app.data.SampleStore
import com.skalabattery.app.shizuku.Diagnostics
import com.skalabattery.app.shizuku.ExactInfo
import com.skalabattery.app.shizuku.ExactReader
import com.skalabattery.app.shizuku.ShizukuBridge
import com.skalabattery.app.shizuku.ShizukuState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val ctx: Application get() = getApplication()

    private val _samples = MutableStateFlow<List<Sample>>(emptyList())
    val samples: StateFlow<List<Sample>> = _samples

    private var lastLevel = -1
    private var lastPlugged = -1

    /** Live reading once a second, only while the screen is visible. */
    val live: StateFlow<LiveBattery> = flow {
        while (true) {
            val b = BatteryReader.read(ctx)
            if (b.level != lastLevel || b.plugged != lastPlugged) {
                lastLevel = b.level
                lastPlugged = b.plugged
                withContext(Dispatchers.IO) {
                    SampleStore.record(ctx, b)
                    _samples.value = SampleStore.all(ctx)
                }
            }
            emit(b)
            delay(1000)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BatteryReader.read(app))

    val shizuku: StateFlow<ShizukuState> = ShizukuBridge.state

    val exact = MutableStateFlow<ExactInfo?>(null)
    val exactLoading = MutableStateFlow(false)
    private var exactJob: Job? = null

    val systemDesign: Int? = DesignCapacity.fromSystem(app)
    val designOverride = MutableStateFlow(Prefs.designOverride(app))

    val diagReport = MutableStateFlow<String?>(null)
    val diagRunning = MutableStateFlow(false)

    init {
        reloadSamples()
        viewModelScope.launch {
            ShizukuBridge.state.collect { if (it == ShizukuState.READY) refreshExact() }
        }
    }

    fun onResume() {
        ShizukuBridge.refresh()
        reloadSamples()
        if (ShizukuBridge.state.value == ShizukuState.READY) refreshExact()
    }

    fun reloadSamples() {
        viewModelScope.launch(Dispatchers.IO) { _samples.value = SampleStore.all(ctx) }
    }

    fun refreshExact() {
        if (exactJob?.isActive == true) return
        exactJob = viewModelScope.launch {
            exactLoading.value = true
            ExactReader.read()?.let { exact.value = it }
            exactLoading.value = false
        }
    }

    fun runDiagnostics() {
        if (diagRunning.value) return
        viewModelScope.launch {
            diagRunning.value = true
            diagReport.value = runCatching { Diagnostics.run(ctx) }.getOrElse { "Diagnostics failed: $it" }
            diagRunning.value = false
        }
    }

    fun setDesignOverride(mah: Int?) {
        Prefs.setDesignOverride(ctx, mah)
        designOverride.value = mah
    }
}

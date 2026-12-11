package com.skalabattery.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.skalabattery.app.data.SampleWorker
import com.skalabattery.app.shizuku.ShizukuBridge
import com.skalabattery.app.ui.AppRoot
import com.skalabattery.app.ui.SkalaTheme

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        ShizukuBridge.init(applicationContext)
        SampleWorker.schedule(applicationContext)
        setContent {
            SkalaTheme { AppRoot(vm) }
        }
    }

    override fun onResume() {
        super.onResume()
        vm.onResume()
    }
}

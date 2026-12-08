package com.ascend.app

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import com.ascend.app.notify.Reminders
import com.ascend.app.ui.AppRoot
import com.ascend.app.ui.AscendTheme

class MainActivity : ComponentActivity() {
    private val vm: GameViewModel by viewModels()
    private val askNotify = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Reminders.ensureChannel(this)
        if (Build.VERSION.SDK_INT >= 33) askNotify.launch(Manifest.permission.POST_NOTIFICATIONS)
        Reminders.scheduleAll(this, vm.state.value)
        setContent { AscendTheme { AppRoot(vm) } }
    }

    override fun onResume() {
        super.onResume()
        // Crossing midnight while the app was in the background triggers the daily check here.
        vm.refresh()
    }
}

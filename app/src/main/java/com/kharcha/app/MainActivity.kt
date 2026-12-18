package com.kharcha.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.mutableStateOf
import com.kharcha.app.ui.KharchaApp
import com.kharcha.app.ui.KharchaTheme

/** What a widget asked the app to open: the Add screen, as expense or income, maybe with a category. */
data class Launch(val type: String, val cat: String?)

class MainActivity : ComponentActivity() {
    private val vm: MainVm by viewModels()
    private val launch = mutableStateOf<Launch?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) launch.value = parse(intent)
        setContent {
            KharchaTheme {
                KharchaApp(vm, launch.value) { launch.value = null }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        launch.value = parse(intent)
    }

    private fun parse(i: Intent?): Launch? {
        val type = i?.getStringExtra("type") ?: return null // "exp", "inc" or "owed"
        return Launch(type, i.getStringExtra("cat"))
    }
}

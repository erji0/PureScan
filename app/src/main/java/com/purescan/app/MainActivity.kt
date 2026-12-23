package com.purescan.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.purescan.app.ui.PureScanRoot
import com.purescan.app.ui.theme.PureScanTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repository = (application as PureScanApp).container.repository
        setContent {
            PureScanTheme {
                PureScanRoot(repository = repository)
            }
        }
    }
}

package com.aplicacionventas.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.aplicacionventas.app.ui.negocios.NegociosApp
import dagger.hilt.android.AndroidEntryPoint
import com.aplicacionventas.app.ui.TemaVentas

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TemaVentas {
                NegociosApp()
            }
        }
    }
}

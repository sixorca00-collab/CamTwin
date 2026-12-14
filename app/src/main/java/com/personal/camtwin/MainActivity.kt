package com.personal.camtwin

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.personal.camtwin.ui.ReferenceSetupScreen
import com.personal.camtwin.ui.theme.CamTwinTheme
import org.opencv.android.OpenCVLoader

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (!OpenCVLoader.initLocal()) Log.e("CamTwin", "OpenCV no cargó")
        setContent {
            CamTwinTheme {
                // La pantalla de cámara aún no existe: Continuar no navega todavía
                ReferenceSetupScreen(onContinue = { _, _ -> })
            }
        }
    }
}

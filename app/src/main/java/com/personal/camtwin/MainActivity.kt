package com.personal.camtwin

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.personal.camtwin.ui.CameraRoute
import com.personal.camtwin.ui.CameraSession
import com.personal.camtwin.ui.ReferenceSetupScreen
import com.personal.camtwin.ui.theme.CamTwinTheme
import org.opencv.android.OpenCVLoader

// Sobrevive a la rotación: la sesión lleva un Bitmap y las fotos no caben en un Bundle
class SessionViewModel : ViewModel() {
    var camera by mutableStateOf<CameraSession?>(null)

    // shortcut: lista cruda de JPEG hasta que exista RamPhotoRepository y la galería
    val captures = mutableStateListOf<ByteArray>()
}

class MainActivity : ComponentActivity() {
    private val session: SessionViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (!OpenCVLoader.initLocal()) Log.e("CamTwin", "OpenCV no cargó")
        setContent {
            CamTwinTheme {
                // Conserva recuadros y sliders del setup mientras se está en la cámara
                val saveable = rememberSaveableStateHolder()
                val camera = session.camera
                if (camera == null) {
                    saveable.SaveableStateProvider("setup") {
                        ReferenceSetupScreen(onContinue = { session.camera = it })
                    }
                } else {
                    BackHandler { session.camera = null }
                    CameraRoute(
                        session = camera,
                        onCaptured = { jpeg ->
                            session.captures += jpeg
                            session.captures.size
                        },
                        onBack = { session.camera = null },
                    )
                }
            }
        }
    }
}

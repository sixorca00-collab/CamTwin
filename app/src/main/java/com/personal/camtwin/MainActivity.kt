package com.personal.camtwin

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import org.opencv.android.OpenCVLoader

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val openCvOk = OpenCVLoader.initLocal()
        setContent {
            MaterialTheme {
                Surface {
                    Text(if (openCvOk) "CamTwin: OpenCV ${OpenCVLoader.OPENCV_VERSION} listo" else "CamTwin: OpenCV no cargó")
                }
            }
        }
    }
}

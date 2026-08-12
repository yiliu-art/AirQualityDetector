package com.example.airqualitydetector

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.util.Log
import android.webkit.ConsoleMessage
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebView
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.example.airqualitydetector.ui.theme.AirQualityDetectorTheme

// The app's HTML/CSS/JS is bundled locally (app/src/main/assets/index.html) — same code as
// github.com/yiliu-art/aqi-particle-webcam. It still needs network at runtime for the
// MediaPipe face model, the Open-Meteo air quality API, and the jsdelivr CDN import.
private const val AIR_QUALITY_APP_URL = "file:///android_asset/index.html"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AirQualityDetectorTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    AirQualityWebView(modifier = Modifier.padding(innerPadding))
                }
            }
        }
    }
}

@Composable
fun AirQualityWebView(modifier: Modifier = Modifier) {
    val context = LocalContext.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasCameraPermission = granted }

    var webView by remember { mutableStateOf<WebView?>(null) }
    BackHandler(enabled = webView?.canGoBack() == true) {
        webView?.goBack()
    }

    AndroidView(
        modifier = modifier.fillMaxSize(),
        factory = { ctx ->
            WebView.setWebContentsDebuggingEnabled(true) // inspect live via chrome://inspect on the Mac
            WebView(ctx).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false
                settings.useWideViewPort = true
                settings.loadWithOverviewMode = true

                webChromeClient = object : WebChromeClient() {
                    override fun onPermissionRequest(request: PermissionRequest) {
                        // The web app's own "Start Camera" button triggers getUserMedia,
                        // which the system routes here — grant it only if the user has
                        // already accepted the app-level runtime CAMERA permission.
                        if (hasCameraPermission) {
                            request.grant(request.resources)
                        } else {
                            request.deny()
                            permissionLauncher.launch(Manifest.permission.CAMERA)
                        }
                    }

                    override fun onConsoleMessage(message: ConsoleMessage): Boolean {
                        Log.d("AirQualityWebView", "${message.message()} (${message.sourceId()}:${message.lineNumber()})")
                        return true
                    }
                }

                loadUrl(AIR_QUALITY_APP_URL)
                webView = this
            }
        }
    )
}

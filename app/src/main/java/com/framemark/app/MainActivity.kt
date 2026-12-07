package com.framemark.app

import android.Manifest
import android.content.ContentValues
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.text.SimpleDateFormat
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                FrameMarkApp()
            }
        }
    }
}

@Composable
private fun FrameMarkApp() {
    val context = LocalContext.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color(0xFF101114)
    ) {
        if (hasCameraPermission) {
            CameraHome()
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(28.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("FrameMark", color = Color.White, fontSize = 30.sp)
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    "Izin kamera diperlukan untuk menampilkan pratinjau dan mengambil foto.",
                    color = Color(0xFFB8BBC3)
                )
                Spacer(modifier = Modifier.height(20.dp))
                Button(onClick = {
                    permissionLauncher.launch(Manifest.permission.CAMERA)
                }) {
                    Text("Izinkan Kamera")
                }
            }
        }
    }
}

@Composable
private fun CameraHome() {
    val context = LocalContext.current
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var captureStatus by remember { mutableStateOf("Kamera siap") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF101114))
            .padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("FrameMark", color = Color.White, fontSize = 23.sp)
            Text("NATIVE CAMERA", color = Color(0xFF9DA3AE), fontSize = 11.sp)
        }

        Spacer(modifier = Modifier.height(14.dp))

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Color(0xFF202329), shape = MaterialTheme.shapes.large)
        ) {
            NativeCameraPreview(
                modifier = Modifier.fillMaxSize(),
                onImageCaptureReady = { imageCapture = it }
            )
            Text(
                "LIVE",
                color = Color.White,
                fontSize = 11.sp,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(14.dp)
                    .background(Color(0xAA111318), CircleShape)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
            Text(
                "Pratinjau kamera FrameMark",
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(16.dp)
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text(
            captureStatus,
            color = Color(0xFFB8BBC3),
            fontSize = 12.sp,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("PHOTO", color = Color.White, fontSize = 13.sp)
            Box(
                modifier = Modifier
                    .background(Color.White, CircleShape)
                    .padding(5.dp)
                    .background(Color(0xFF101114), CircleShape)
                    .padding(18.dp)
                    .background(Color.White, CircleShape)
                    .padding(9.dp)
            )
            Text("VIDEO", color = Color(0xFF9DA3AE), fontSize = 13.sp)
        }

        Spacer(modifier = Modifier.height(10.dp))
        Button(
            modifier = Modifier.fillMaxWidth(),
            enabled = imageCapture != null,
            onClick = {
                val capture = imageCapture ?: return@Button
                val fileName = "FrameMark_" +
                    SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)
                        .format(System.currentTimeMillis()) + ".jpg"
                val contentValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
                    put(
                        MediaStore.Images.Media.RELATIVE_PATH,
                        "Pictures/FrameMark"
                    )
                }
                val outputOptions = ImageCapture.OutputFileOptions.Builder(
                    context.contentResolver,
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    contentValues
                ).build()

                captureStatus = "Mengambil foto..."
                capture.takePicture(
                    outputOptions,
                    ContextCompat.getMainExecutor(context),
                    object : ImageCapture.OnImageSavedCallback {
                        override fun onImageSaved(
                            outputFileResults: ImageCapture.OutputFileResults
                        ) {
                            captureStatus = "Foto tersimpan di Pictures/FrameMark"
                            Toast.makeText(
                                context,
                                "Foto berhasil disimpan",
                                Toast.LENGTH_SHORT
                            ).show()
                        }

                        override fun onError(exception: ImageCaptureException) {
                            captureStatus = "Gagal mengambil foto: ${exception.message ?: "kesalahan kamera"}"
                            Toast.makeText(
                                context,
                                captureStatus,
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                )
            }
        ) {
            Text("AMBIL FOTO")
        }
    }
}

@Composable
private fun NativeCameraPreview(
    modifier: Modifier = Modifier,
    onImageCaptureReady: (ImageCapture) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val cameraProviderFuture = remember { ProcessCameraProvider.getInstance(context) }

    AndroidView(
        modifier = modifier,
        factory = { viewContext ->
            PreviewView(viewContext).apply {
                scaleType = PreviewView.ScaleType.FILL_CENTER
                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                val previewView = this
                val mainExecutor = ContextCompat.getMainExecutor(context)
                cameraProviderFuture.addListener({
                    val cameraProvider = cameraProviderFuture.get()
                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }
                    val capture = ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .build()
                    try {
                        cameraProvider.unbindAll()
                        cameraProvider.bindToLifecycle(
                            lifecycleOwner,
                            CameraSelector.DEFAULT_BACK_CAMERA,
                            preview,
                            capture
                        )
                        onImageCaptureReady(capture)
                    } catch (exception: Exception) {
                        Toast.makeText(
                            context,
                            "Kamera tidak dapat dijalankan: ${exception.message}",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }, mainExecutor)
            }
        }
    )

    DisposableEffect(lifecycleOwner) {
        onDispose {
            // CameraX releases lifecycle-bound camera use cases automatically.
        }
    }
}

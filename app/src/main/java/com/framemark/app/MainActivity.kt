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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { FrameMarkApp() } }
    }
}

@Composable
private fun FrameMarkApp() {
    val context = LocalContext.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { hasCameraPermission = it }

    Surface(Modifier.fillMaxSize(), color = Color(0xFF101114)) {
        if (hasCameraPermission) {
            CameraHome()
        } else {
            Column(
                Modifier.fillMaxSize().padding(28.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("FrameMark", color = Color.White, fontSize = 30.sp)
                Spacer(Modifier.height(12.dp))
                Text(
                    "Izin kamera diperlukan untuk menggunakan FrameMark.",
                    color = Color(0xFFB8BBC3)
                )
                Spacer(Modifier.height(20.dp))
                Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) {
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
    var showEditor by remember { mutableStateOf(false) }
    var brand by remember { mutableStateOf("FRAMEMARK") }
    var caption by remember { mutableStateOf("Captured with FrameMark") }
    var watermarkColor by remember { mutableStateOf(Color.White) }
    var watermarkAlpha by remember { mutableFloatStateOf(0.92f) }
    var watermarkScale by remember { mutableFloatStateOf(1f) }
    var locationLine by remember { mutableStateOf("Lokasi akan ditambahkan") }
    var showDate by remember { mutableStateOf(true) }

    Column(
        Modifier.fillMaxSize().background(Color(0xFF101114)).padding(16.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text("FrameMark", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                Text("NATIVE CAMERA", color = Color(0xFF9299A5), fontSize = 10.sp)
            }
            Button(onClick = { showEditor = !showEditor }) {
                Text(if (showEditor) "Tutup Editor" else "Watermark")
            }
        }

        Spacer(Modifier.height(12.dp))

        Box(
            Modifier.weight(1f).fillMaxWidth()
                .background(Color(0xFF202329), RoundedCornerShape(22.dp))
        ) {
            NativeCameraPreview(
                modifier = Modifier.fillMaxSize(),
                onImageCaptureReady = { imageCapture = it }
            )
            Text(
                "LIVE",
                color = Color.White,
                fontSize = 10.sp,
                modifier = Modifier.align(Alignment.TopStart).padding(14.dp)
                    .background(Color(0xAA111318), CircleShape)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
            Column(
                Modifier.align(Alignment.BottomStart).padding(16.dp)
                    .alpha(watermarkAlpha)
                    .background(Color(0x990A0B0D), RoundedCornerShape(12.dp))
                    .padding(12.dp)
            ) {
                Text(
                    brand.ifBlank { "FRAMEMARK" },
                    color = watermarkColor,
                    fontSize = (14 * watermarkScale).sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(caption, color = watermarkColor, fontSize = 10.sp)
                Text(locationLine, color = watermarkColor, fontSize = 9.sp)
                if (showDate) {
                    Text(
                        SimpleDateFormat("dd MMM yyyy • HH:mm", Locale("id", "ID"))
                            .format(Date()),
                        color = watermarkColor,
                        fontSize = 9.sp
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Text(captureStatus, color = Color(0xFFB8BBC3), fontSize = 11.sp)
        Spacer(Modifier.height(10.dp))

        if (showEditor) {
            Column(
                Modifier.fillMaxWidth()
                    .background(Color(0xFF1B1E24), RoundedCornerShape(18.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("EDITOR WATERMARK", color = Color.White, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = brand,
                    onValueChange = { brand = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Nama brand") }
                )
                OutlinedTextField(
                    value = caption,
                    onValueChange = { caption = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Keterangan") }
                )
                OutlinedTextField(
                    value = locationLine,
                    onValueChange = { locationLine = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Baris lokasi (manual sementara)") }
                )
                Text("Ukuran watermark: ${(watermarkScale * 100).toInt()}%", color = Color.White, fontSize = 12.sp)
                Slider(
                    value = watermarkScale,
                    onValueChange = { watermarkScale = it },
                    valueRange = 0.75f..1.5f
                )
                Text("Opasitas: ${(watermarkAlpha * 100).toInt()}%", color = Color.White, fontSize = 12.sp)
                Slider(
                    value = watermarkAlpha,
                    onValueChange = { watermarkAlpha = it },
                    valueRange = 0.25f..1f
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { watermarkColor = Color.White }) { Text("Putih") }
                    Button(onClick = { watermarkColor = Color(0xFFFFC857) }) { Text("Emas") }
                    Button(onClick = { watermarkColor = Color(0xFF80D8FF) }) { Text("Biru") }
                }
                Button(onClick = { showDate = !showDate }) {
                    Text(if (showDate) "Sembunyikan tanggal" else "Tampilkan tanggal")
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        Button(
            modifier = Modifier.fillMaxWidth(),
            enabled = imageCapture != null,
            onClick = {
                val capture = imageCapture ?: return@Button
                val fileName = "FrameMark_" +
                    SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(System.currentTimeMillis()) + ".jpg"
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/FrameMark")
                }
                val options = ImageCapture.OutputFileOptions.Builder(
                    context.contentResolver,
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    values
                ).build()
                captureStatus = "Mengambil foto..."
                capture.takePicture(options, ContextCompat.getMainExecutor(context),
                    object : ImageCapture.OnImageSavedCallback {
                        override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                            captureStatus = "Foto tersimpan di Pictures/FrameMark"
                            Toast.makeText(context, "Foto berhasil disimpan", Toast.LENGTH_SHORT).show()
                        }
                        override fun onError(exception: ImageCaptureException) {
                            captureStatus = "Gagal mengambil foto: ${exception.message ?: "kesalahan kamera"}"
                            Toast.makeText(context, captureStatus, Toast.LENGTH_LONG).show()
                        }
                    }
                )
            }
        ) { Text("AMBIL FOTO") }
        Text(
            "Catatan: watermark saat ini tampil sebagai pratinjau layar. Tahap berikutnya akan menanam watermark ke file foto.",
            color = Color(0xFF858D99),
            fontSize = 10.sp
        )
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
                cameraProviderFuture.addListener({
                    val provider = cameraProviderFuture.get()
                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }
                    val capture = ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .build()
                    try {
                        provider.unbindAll()
                        provider.bindToLifecycle(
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
                }, ContextCompat.getMainExecutor(context))
            }
        }
    )
    DisposableEffect(lifecycleOwner) {
        onDispose { }
    }
}

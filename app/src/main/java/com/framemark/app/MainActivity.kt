package com.framemark.app

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import android.os.Bundle
import android.net.Uri
import android.graphics.Color as AndroidColor
import android.widget.ImageView
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.StaticOverlaySettings
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Context.frameMarkDataStore by preferencesDataStore(name = "framemark_settings")

private object SettingKeys {
    val brand = stringPreferencesKey("brand")
    val caption = stringPreferencesKey("caption")
    val watermarkColor = intPreferencesKey("watermark_color")
    val watermarkAlpha = floatPreferencesKey("watermark_alpha")
    val watermarkScale = floatPreferencesKey("watermark_scale")
    val showDate = booleanPreferencesKey("show_date")
    val locationLine = stringPreferencesKey("location_line")
}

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
    var showGallery by remember { mutableStateOf(false) }
    BackHandler(enabled = showGallery) { showGallery = false }
    val context = LocalContext.current
    var settingsLoaded by remember { mutableStateOf(false) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var videoCapture by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
    var activeRecording by remember { mutableStateOf<Recording?>(null) }
    var cameraMode by remember { mutableStateOf("FOTO") }
    var activeCamera by remember { mutableStateOf<Camera?>(null) }
    var zoomRatio by remember { mutableFloatStateOf(1f) }
    var maxZoomRatio by remember { mutableFloatStateOf(1f) }
    var captureStatus by remember { mutableStateOf("Kamera siap") }
    var showEditor by remember { mutableStateOf(false) }
    var brand by remember { mutableStateOf("FRAMEMARK") }
    var caption by remember { mutableStateOf("Captured with FrameMark") }
    var watermarkColor by remember { mutableStateOf(Color.White) }
    var watermarkAlpha by remember { mutableFloatStateOf(0.92f) }
    var watermarkScale by remember { mutableFloatStateOf(1f) }
    var locationLine by remember { mutableStateOf("Lokasi belum diambil") }
    var gpsStatus by remember { mutableStateOf("Lokasi GPS belum diambil") }
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true || grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            gpsStatus = "Izin lokasi diberikan. Mengambil GPS..."
            requestCurrentLocation(context) { result ->
                if (result.startsWith("GPS:")) {
                    gpsStatus = "GPS didapat. Mencari nama wilayah..."
                    resolveLocationLabel(context, result) { label ->
                        locationLine = label
                        gpsStatus = if (label == result) "Koordinat didapat; nama wilayah tidak tersedia" else "Lokasi wilayah berhasil diperbarui"
                    }
                } else {
                    locationLine = result
                    gpsStatus = result
                }
            }
        } else gpsStatus = "Izin lokasi ditolak. Aktifkan izin lokasi untuk memakai GPS."
    }
    var showDate by remember { mutableStateOf(true) }

    // Read the first real DataStore emission before enabling autosave.
    // An initial emptyPreferences() value can mark defaults as loaded too early.
    LaunchedEffect(context) {
        val prefs = context.frameMarkDataStore.data.first()
        brand = prefs[SettingKeys.brand] ?: "FRAMEMARK"
        caption = prefs[SettingKeys.caption] ?: "Captured with FrameMark"
        watermarkColor = Color(prefs[SettingKeys.watermarkColor] ?: Color.White.toArgb())
        watermarkAlpha = prefs[SettingKeys.watermarkAlpha] ?: 0.92f
        watermarkScale = prefs[SettingKeys.watermarkScale] ?: 1f
        showDate = prefs[SettingKeys.showDate] ?: true
        locationLine = prefs[SettingKeys.locationLine] ?: "Lokasi belum diambil"
        settingsLoaded = true
    }

    // One long-lived collector serializes every edit; rapid typing cannot cancel an in-flight save.
    LaunchedEffect(settingsLoaded) {
        if (settingsLoaded) {
            snapshotFlow {
                listOf(
                    brand, caption, watermarkColor.toArgb(), watermarkAlpha,
                    watermarkScale, showDate, locationLine
                )
            }.collect { values ->
                context.frameMarkDataStore.edit { prefs ->
                    prefs[SettingKeys.brand] = values[0] as String
                    prefs[SettingKeys.caption] = values[1] as String
                    prefs[SettingKeys.watermarkColor] = values[2] as Int
                    prefs[SettingKeys.watermarkAlpha] = values[3] as Float
                    prefs[SettingKeys.watermarkScale] = values[4] as Float
                    prefs[SettingKeys.showDate] = values[5] as Boolean
                    prefs[SettingKeys.locationLine] = values[6] as String
                }
            }
        }
    }

    var lensFacing by remember { mutableStateOf(CameraSelector.LENS_FACING_BACK) }
    var flashEnabled by remember { mutableStateOf(false) }
    var nightModeEnabled by remember { mutableStateOf(false) }
    var panelExpanded by remember { mutableStateOf(false) }
    var gridEnabled by remember { mutableStateOf(true) }
    LaunchedEffect(activeCamera, cameraMode, flashEnabled) {
        // Use the torch continuously for video; still photos use ImageCapture flash mode.
        activeCamera?.cameraControl?.enableTorch(cameraMode == "VIDEO" && flashEnabled)
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val recorder = videoCapture
        if (granted && recorder != null) {
            startFrameMarkRecording(context, recorder, true, brand, caption, locationLine, watermarkColor.toArgb(), watermarkAlpha, watermarkScale, showDate) { recording ->
                activeRecording = recording
                captureStatus = "Merekam video..."
            }
        } else {
            captureStatus = "Izin mikrofon ditolak. Video tidak direkam."
        }
    }

    if (showGallery) {
        GalleryScreen(onBack = { showGallery = false })
    } else {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().background(Color(0xFF08090B))
        ) {
            Box(
                Modifier.weight(1f).fillMaxWidth()
                    .background(Color(0xFF17191D))
            ) {
                NativeCameraPreview(
                    modifier = Modifier.fillMaxSize(),
                    lensFacing = lensFacing,
                    onCameraReady = { camera, capture, video ->
                        activeCamera = camera
                        imageCapture = capture
                        videoCapture = video
                        maxZoomRatio = camera.cameraInfo.zoomState.value?.maxZoomRatio ?: 1f
                        zoomRatio = 1f
                    }
                )
                if (gridEnabled) {
                    Canvas(Modifier.fillMaxSize()) {
                        val thirdW = size.width / 3f
                        val thirdH = size.height / 3f
                        val gridColor = Color.White.copy(alpha = 0.30f)
                        for (i in 1..2) {
                            drawLine(gridColor, androidx.compose.ui.geometry.Offset(thirdW * i, 0f), androidx.compose.ui.geometry.Offset(thirdW * i, size.height), strokeWidth = 1.dp.toPx())
                            drawLine(gridColor, androidx.compose.ui.geometry.Offset(0f, thirdH * i), androidx.compose.ui.geometry.Offset(size.width, thirdH * i), strokeWidth = 1.dp.toPx())
                        }
                    }
                }
                Row(
                    Modifier.align(Alignment.TopCenter).padding(top = 14.dp)
                        .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0x552A2D33), Color(0x3320242A))), RoundedCornerShape(28.dp))
                        .border(1.dp, Color(0x44FFFFFF), RoundedCornerShape(28.dp))
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CameraToolButton(if (flashEnabled) "⚡" else "ϟ̸", "Flash", selected = flashEnabled) { flashEnabled = !flashEnabled }
                    CameraToolButton(if (nightModeEnabled) "☾" else "☽", "Mode malam", selected = nightModeEnabled) {
                        nightModeEnabled = !nightModeEnabled
                        val exposure = activeCamera?.cameraInfo?.exposureState
                        val target = if (nightModeEnabled) exposure?.exposureCompensationRange?.upper ?: 0 else 0
                        activeCamera?.cameraControl?.setExposureCompensationIndex(target)
                    }
                }
                Column(
                    Modifier.align(Alignment.BottomStart).padding(start = 16.dp, end = 16.dp, bottom = 20.dp)
                        .alpha(watermarkAlpha)
                ) {
                    Text(
                        brand.ifBlank { "SHOT ON FRAMEMARK" },
                        color = watermarkColor,
                        fontSize = (14 * watermarkScale).sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.5.sp
                    )
                    if (showDate) {
                        Text(
                            SimpleDateFormat("HH:mm", Locale("id", "ID")).format(Date()),
                            color = watermarkColor,
                            fontSize = (34 * watermarkScale).sp,
                            fontWeight = FontWeight.ExtraBold,
                            lineHeight = (36 * watermarkScale).sp
                        )
                    }
                    Text(caption, color = watermarkColor, fontSize = 10.sp)
                    Text(locationLine, color = watermarkColor, fontSize = 9.sp)
                }
            }

            if (captureStatus != "Kamera siap") {
                Text(
                    captureStatus,
                    color = Color(0xFFB8BBC3),
                    fontSize = 10.sp,
                    modifier = Modifier.fillMaxWidth().background(Color(0xFF08090B)).padding(horizontal = 18.dp, vertical = 4.dp)
                )
            }

            if (showEditor) {
                Column(
                    Modifier.fillMaxWidth()
                        .background(Color(0xFF1B1E24), RoundedCornerShape(18.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("EDITOR WATERMARK", color = Color.White, fontWeight = FontWeight.Bold)
                        Button(onClick = { showEditor = false }) {
                            Text("TUTUP ✕")
                        }
                    }
                    OutlinedTextField(
                        value = brand,
                        onValueChange = { brand = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Nama brand") },
                        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedLabelColor = Color(0xFF80D8FF),
                            unfocusedLabelColor = Color(0xFFB8BBC3),
                            cursorColor = Color(0xFF80D8FF),
                            focusedBorderColor = Color(0xFF80D8FF),
                            unfocusedBorderColor = Color(0xFF687080),
                            focusedContainerColor = Color(0xFF242832),
                            unfocusedContainerColor = Color(0xFF242832)
                        )
                    )
                    OutlinedTextField(
                        value = caption,
                        onValueChange = { caption = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Keterangan") },
                        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedLabelColor = Color(0xFF80D8FF),
                            unfocusedLabelColor = Color(0xFFB8BBC3),
                            cursorColor = Color(0xFF80D8FF),
                            focusedBorderColor = Color(0xFF80D8FF),
                            unfocusedBorderColor = Color(0xFF687080),
                            focusedContainerColor = Color(0xFF242832),
                            unfocusedContainerColor = Color(0xFF242832)
                        )
                    )
                    OutlinedTextField(
                        value = locationLine,
                        onValueChange = { locationLine = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Lokasi GPS (bisa diedit)") },
                        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedLabelColor = Color(0xFF80D8FF),
                            unfocusedLabelColor = Color(0xFFB8BBC3),
                            cursorColor = Color(0xFF80D8FF),
                            focusedBorderColor = Color(0xFF80D8FF),
                            unfocusedBorderColor = Color(0xFF687080),
                            focusedContainerColor = Color(0xFF242832),
                            unfocusedContainerColor = Color(0xFF242832)
                        )
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                            val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                            if (fine || coarse) {
                                gpsStatus = "Mengambil lokasi..."
                                requestCurrentLocation(context) { result ->
                                    if (result.startsWith("GPS:")) {
                                        gpsStatus = "GPS didapat. Mencari nama wilayah..."
                                        resolveLocationLabel(context, result) { label ->
                                            locationLine = label
                                            gpsStatus = if (label == result) "Koordinat didapat; nama wilayah tidak tersedia" else "Lokasi wilayah berhasil diperbarui"
                                        }
                                    } else {
                                        locationLine = result
                                        gpsStatus = result
                                    }
                                }
                            } else locationPermissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                        }) { Text("AMBIL GPS") }
                        Text(gpsStatus, color = Color(0xFFB8BBC3), fontSize = 10.sp, modifier = Modifier.weight(1f))
                    }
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
    
            if (cameraMode == "FOTO") {
            Row(Modifier.fillMaxWidth().padding(horizontal = 28.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Button(
                modifier = Modifier.size(68.dp).clip(CircleShape).border(4.dp, Color(0xFFB8BBC3), CircleShape),
                shape = CircleShape,
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = Color(0xFF151619),
                    disabledContainerColor = Color(0xFF55575B),
                    disabledContentColor = Color(0xFF222326)
                ),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                enabled = imageCapture != null && activeRecording == null,
                onClick = {
                    val capture = imageCapture ?: return@Button
                    capture.flashMode = if (flashEnabled) ImageCapture.FLASH_MODE_ON else ImageCapture.FLASH_MODE_OFF
                    val stamp = System.currentTimeMillis()
                    val timeLabel = SimpleDateFormat("dd MMM yyyy • HH:mm", Locale("id", "ID")).format(Date(stamp))
                    val fileName = "FrameMark_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(stamp)) + ".jpg"
                    val tempFile = java.io.File(context.cacheDir, "framemark_capture_$stamp.jpg")
                    val tempOptions = ImageCapture.OutputFileOptions.Builder(tempFile).build()
                    captureStatus = "Mengambil foto..."
                    capture.takePicture(tempOptions, ContextCompat.getMainExecutor(context),
                        object : ImageCapture.OnImageSavedCallback {
                            override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                                captureStatus = "Memproses watermark..."
                                Thread {
                                    var savedUri: android.net.Uri? = null
                                    try {
                                        val source = android.graphics.BitmapFactory.decodeFile(tempFile.absolutePath)
                                            ?: throw IllegalStateException("Foto kamera tidak dapat dibaca")
                                        val exif = androidx.exifinterface.media.ExifInterface(tempFile.absolutePath)
                                        val orientation = exif.getAttributeInt(
                                            androidx.exifinterface.media.ExifInterface.TAG_ORIENTATION,
                                            androidx.exifinterface.media.ExifInterface.ORIENTATION_NORMAL
                                        )
                                        val rotation = when (orientation) {
                                            androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                                            androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                                            androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                                            else -> 0f
                                        }
                                        val upright = if (rotation != 0f) {
                                            val matrix = android.graphics.Matrix().apply { postRotate(rotation) }
                                            android.graphics.Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
                                                .also { if (it !== source) source.recycle() }
                                        } else source
    
                                        val finalBitmap = upright.copy(android.graphics.Bitmap.Config.ARGB_8888, true)
                                            ?: throw IllegalStateException("Gagal menyiapkan foto")
                                        upright.recycle()
                                        val canvas = android.graphics.Canvas(finalBitmap)
                                        val densityScale = finalBitmap.width / 1080f
                                        val pad = 22f * densityScale
                                        val titleSize = 34f * densityScale * watermarkScale
                                        val bodySize = 21f * densityScale * watermarkScale
                                        val lines = mutableListOf(
                                            brand.ifBlank { "FRAMEMARK" },
                                            caption,
                                            locationLine
                                        ).filter { it.isNotBlank() }.toMutableList()
                                        if (showDate) lines.add(timeLabel)
    
                                        val titlePaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                                            color = watermarkColor.toArgb()
                                            textSize = titleSize
                                            typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
                                            setShadowLayer(3f * densityScale, 1f * densityScale, 1f * densityScale, android.graphics.Color.BLACK)
                                        }
                                        val bodyPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                                            color = watermarkColor.toArgb()
                                            textSize = bodySize
                                            typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.NORMAL)
                                            setShadowLayer(3f * densityScale, 1f * densityScale, 1f * densityScale, android.graphics.Color.BLACK)
                                        }
                                        val textWidths = lines.mapIndexed { index, line ->
                                            (if (index == 0) titlePaint else bodyPaint).measureText(line)
                                        }
                                        val blockWidth = (textWidths.maxOrNull() ?: 0f) + pad * 2
                                        val lineHeights = lines.mapIndexed { index, _ ->
                                            if (index == 0) titleSize * 1.25f else bodySize * 1.45f
                                        }
                                        val blockHeight = lineHeights.sum() + pad * 2
                                        val left = pad * 1.4f
                                        val bottom = finalBitmap.height - pad * 1.4f
                                        val bgPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                                            color = android.graphics.Color.argb((150 * watermarkAlpha).toInt(), 10, 11, 13)
                                        }
                                        canvas.drawRoundRect(
                                            left, bottom - blockHeight, left + blockWidth, bottom,
                                            18f * densityScale, 18f * densityScale, bgPaint
                                        )
                                        var baseline = bottom - pad
                                        lines.forEachIndexed { index, line ->
                                            val paint = if (index == 0) titlePaint else bodyPaint
                                            canvas.drawText(line, left + pad, baseline - (lineHeights[index] - paint.textSize) / 2f, paint)
                                            baseline -= lineHeights[index]
                                        }
    
                                        val values = ContentValues().apply {
                                            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                                            put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
                                            if (android.os.Build.VERSION.SDK_INT >= 29) {
                                                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/FrameMark")
                                                put(MediaStore.Images.Media.IS_PENDING, 1)
                                            }
                                        }
                                        savedUri = context.contentResolver.insert(
                                            MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values
                                        ) ?: throw IllegalStateException("Tidak dapat membuat file di galeri")
                                        context.contentResolver.openOutputStream(savedUri!!)?.use { stream ->
                                            if (!finalBitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 95, stream)) {
                                                throw IllegalStateException("Gagal menyimpan JPEG")
                                            }
                                        } ?: throw IllegalStateException("Tidak dapat membuka file galeri")
                                        finalBitmap.recycle()
                                        if (android.os.Build.VERSION.SDK_INT >= 29) {
                                            val ready = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
                                            context.contentResolver.update(savedUri!!, ready, null, null)
                                        }
                                        android.os.Handler(context.mainLooper).post {
                                            captureStatus = "Foto + watermark tersimpan di Pictures/FrameMark"
                                            Toast.makeText(context, "Foto berhasil disimpan dengan watermark", Toast.LENGTH_LONG).show()
                                        }
                                    } catch (error: Exception) {
                                        savedUri?.let { context.contentResolver.delete(it, null, null) }
                                        android.os.Handler(context.mainLooper).post {
                                            captureStatus = "Gagal memproses foto: ${error.message ?: "kesalahan"}"
                                            Toast.makeText(context, captureStatus, Toast.LENGTH_LONG).show()
                                        }
                                    } finally {
                                        tempFile.delete()
                                    }
                                }.start()
                            }
                            override fun onError(exception: ImageCaptureException) {
                                tempFile.delete()
                                captureStatus = "Gagal mengambil foto: ${exception.message ?: "kesalahan kamera"}"
                                Toast.makeText(context, captureStatus, Toast.LENGTH_LONG).show()
                            }
                        }
                    )
                }
            ) { Text("●", fontSize = 25.sp) }
            CameraToolButton("⠿", "Menu kamera", selected = panelExpanded) { panelExpanded = !panelExpanded }
            }
            Text(
                "Watermark akan disatukan ke file JPEG sebelum disimpan ke galeri.",
                color = Color(0xFF858D99),
                fontSize = 10.sp
            )
            } else {
                Row(Modifier.fillMaxWidth().padding(horizontal = 28.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                Button(
                    modifier = Modifier.size(68.dp).clip(CircleShape).border(4.dp, Color(0xFFB8BBC3), CircleShape),
                    shape = CircleShape,
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = Color(0xFFE53945), contentColor = Color.White, disabledContainerColor = Color(0xFF6A3438), disabledContentColor = Color.White),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                    enabled = videoCapture != null,
                    onClick = {
                        if (activeRecording != null) {
                            activeRecording?.stop()
                            activeRecording = null
                            captureStatus = "Menyelesaikan video..."
                        } else {
                            val hasAudio = ContextCompat.checkSelfPermission(
                                context, Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasAudio) {
                                videoCapture?.let { recorder ->
                                    startFrameMarkRecording(context, recorder, true, brand, caption, locationLine, watermarkColor.toArgb(), watermarkAlpha, watermarkScale, showDate) { recording ->
                                        activeRecording = recording
                                        captureStatus = "Merekam video..."
                                    }
                                }
                            } else {
                                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                    }
                ) { Text(if (activeRecording != null) "■" else "●", fontSize = 25.sp) }
                CameraToolButton("⠿", "Menu kamera", selected = panelExpanded) { panelExpanded = !panelExpanded }
                }
                Text(
                    "Video disimpan ke Movies/FrameMark. Watermark permanen diproses otomatis setelah rekaman selesai.",
                    color = Color(0xFF858D99),
                    fontSize = 10.sp
                )
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 7.dp)
                    .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0x663B414B), Color(0x33212630), Color(0x55383D46))), RoundedCornerShape(34.dp))
                    .border(1.dp, Color(0x55FFFFFF), RoundedCornerShape(34.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
            ) {
                CameraToolButton("▧", "Galeri", onClick = { showGallery = true })
                Row(Modifier.weight(1f).padding(horizontal = 5.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    listOf("VIDEO", "FOTO").forEach { mode ->
                        val selected = cameraMode == mode
                        Box(
                            Modifier.background(
                                if (selected) androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFFFFE07A), Color(0xFFD9A928), Color(0xFFFFD45C)))
                                else androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0x11FFFFFF), Color(0x08FFFFFF))), RoundedCornerShape(24.dp)
                            ).border(1.dp, if (selected) Color(0x88FFF0B0) else Color(0x22FFFFFF), RoundedCornerShape(24.dp))
                                .clickable(enabled = activeRecording == null) { cameraMode = mode }
                                .padding(horizontal = 15.dp, vertical = 10.dp), contentAlignment = Alignment.Center
                        ) { Text(mode, color = if (selected) Color(0xFF262016) else Color(0xFFE3E5E9), fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.7.sp) }
                    }
                }
                CameraToolButton("⟳", "Alih kamera", onClick = {
                    lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK) CameraSelector.LENS_FACING_FRONT else CameraSelector.LENS_FACING_BACK
                    imageCapture = null; videoCapture = null; activeCamera = null; zoomRatio = 1f
                })
            }
            Column(
                Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 5.dp)
                    .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0x332D333D), Color(0x553C424C), Color(0x33252A32))), RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 18.dp, bottomEnd = 18.dp))
                    .border(1.dp, Color(0x44FFFFFF), RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 18.dp, bottomEnd = 18.dp))
                    .clickable { panelExpanded = !panelExpanded }.padding(horizontal = 16.dp, vertical = 9.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(Modifier.width(48.dp).height(5.dp).background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFFDDE2E9), Color(0x88AEB6C2), Color(0xFFE8ECF2))), RoundedCornerShape(8.dp)))
                if (panelExpanded) {
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                        CameraToolButton("▦", "Grid", selected = gridEnabled) { gridEnabled = !gridEnabled }
                        CameraToolButton("✧", "Watermark", selected = showEditor) { showEditor = !showEditor }
                        CameraToolButton("＋", "Zoom", onClick = {
                            val presets = listOf(1f, 2f, 3f).filter { it <= maxZoomRatio + 0.01f }
                            val current = presets.indexOfFirst { kotlin.math.abs(it - zoomRatio) < 0.12f }
                            val next = presets[(current + 1).coerceAtLeast(0) % presets.size]
                            zoomRatio = next; activeCamera?.cameraControl?.setZoomRatio(next)
                        })
                    }
                    Text("PENGATURAN KAMERA", color = Color(0xFFCDD2DA), fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp, modifier = Modifier.padding(top = 7.dp))
                }
            }
        }
    }
}


@Composable
private fun CameraToolButton(
    symbol: String,
    description: String,
    selected: Boolean = false,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier.size(38.dp)
            .background(
                if (selected) Color(0xFF4B4522) else Color(0x1FFFFFFF),
                CircleShape
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(symbol, color = if (selected) Color(0xFFEAD64B) else Color.White, fontSize = 18.sp)
    }
}

@Composable
private fun CameraZoomPreset(
    label: String,
    current: Float,
    target: Float,
    maximum: Float,
    onSelect: (Float) -> Unit
) {
    val active = kotlin.math.abs(current - target) < 0.12f
    Box(
        modifier = Modifier.padding(start = 3.dp).background(
            if (active) Color(0xFF4A4528) else Color(0x1FFFFFFF),
            CircleShape
        ).clickable { onSelect(target.coerceIn(1f, maximum)) }.padding(horizontal = 10.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = if (active) Color(0xFFEAD64B) else Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

private data class FrameMarkMedia(val uri: Uri, val name: String, val isVideo: Boolean)

@Composable
private fun VideoThumbnail(uri: Uri) {
    val context = LocalContext.current
    var thumbnail by remember(uri) { mutableStateOf<android.graphics.Bitmap?>(null) }

    LaunchedEffect(uri) {
        thumbnail = withContext(Dispatchers.IO) {
            val retriever = android.media.MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                retriever.getFrameAtTime(
                    1_000_000L,
                    android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                )
            } catch (_: Exception) {
                null
            } finally {
                runCatching { retriever.release() }
            }
        }
    }

    Box(
        Modifier.fillMaxWidth().height(132.dp)
            .background(Color(0xFF303642), RoundedCornerShape(6.dp)),
        contentAlignment = Alignment.Center
    ) {
        val frame = thumbnail
        if (frame != null) {
            Image(
                bitmap = frame.asImageBitmap(),
                contentDescription = "Cuplikan video",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        }
        Text(
            "▶",
            color = Color.White,
            fontSize = 24.sp,
            modifier = Modifier
                .background(Color(0x990A0B0D), CircleShape)
                .padding(horizontal = 11.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun GalleryScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var media by remember { mutableStateOf<List<FrameMarkMedia>>(emptyList()) }
    var selected by remember { mutableStateOf<FrameMarkMedia?>(null) }
    var deleteTarget by remember { mutableStateOf<FrameMarkMedia?>(null) }
    var loading by remember { mutableStateOf(true) }
    var refresh by remember { mutableStateOf(0) }
    var filter by remember { mutableStateOf("SEMUA") }

    LaunchedEffect(refresh) {
        loading = true
        media = withContext(Dispatchers.IO) {
            val found = mutableListOf<FrameMarkMedia>()
            val imageCollection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            val imageProjection = arrayOf(MediaStore.Images.Media._ID, MediaStore.Images.Media.DISPLAY_NAME)
            context.contentResolver.query(
                imageCollection, imageProjection,
                "${MediaStore.Images.Media.RELATIVE_PATH} = ?",
                arrayOf("Pictures/FrameMark/"),
                "${MediaStore.Images.Media.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    found.add(FrameMarkMedia(Uri.withAppendedPath(imageCollection, id.toString()), cursor.getString(nameCol) ?: "FrameMark.jpg", false))
                }
            }
            val videoCollection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            val videoProjection = arrayOf(MediaStore.Video.Media._ID, MediaStore.Video.Media.DISPLAY_NAME)
            context.contentResolver.query(
                videoCollection, videoProjection,
                "${MediaStore.Video.Media.RELATIVE_PATH} = ?",
                arrayOf("Movies/FrameMark/"),
                "${MediaStore.Video.Media.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    found.add(FrameMarkMedia(Uri.withAppendedPath(videoCollection, id.toString()), cursor.getString(nameCol) ?: "FrameMark.mp4", true))
                }
            }
            found.sortedByDescending { item ->
                runCatching {
                    context.contentResolver.query(item.uri, arrayOf(MediaStore.MediaColumns.DATE_ADDED), null, null, null)?.use {
                        if (it.moveToFirst()) it.getLong(0) else 0L
                    } ?: 0L
                }.getOrDefault(0L)
            }
        }
        loading = false
    }

    val visibleMedia = media.filter {
        filter == "SEMUA" || (filter == "FOTO" && !it.isVideo) || (filter == "VIDEO" && it.isVideo)
    }

    Column(
        Modifier.fillMaxSize()
            .background(Color(0xFFF8F8FA))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("Galeri FrameMark", color = Color(0xFF202126), fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                Text("${media.count { !it.isVideo }} foto • ${media.count { it.isVideo }} video", color = Color(0xFF858991), fontSize = 11.sp)
            }
            Text(
                "↻ Perbarui",
                color = Color(0xFF4C5159),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(9.dp))
                    .background(Color(0xFFEEF0F2))
                    .clickable { refresh++ }
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            )
            Spacer(Modifier.size(7.dp))
            Text(
                "Tutup ×",
                color = Color(0xFF4C5159),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(9.dp))
                    .background(Color(0xFFEEF0F2))
                    .clickable(onClick = onBack)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            )
        }

        Spacer(Modifier.height(12.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf("SEMUA", "FOTO", "VIDEO").forEach { tab ->
                val active = filter == tab
                Text(
                    tab,
                    color = if (active) Color.White else Color(0xFF555A62),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (active) Color(0xFF282B30) else Color(0xFFEEF0F2))
                        .clickable { filter = tab; selected = null }
                        .padding(horizontal = 16.dp, vertical = 9.dp)
                )
            }
            Spacer(Modifier.weight(1f))
            Text("${visibleMedia.size} item", color = Color(0xFF858991), fontSize = 10.sp)
        }

        selected?.let { item ->
            Spacer(Modifier.height(12.dp))
            Box(
                Modifier.fillMaxWidth().height(220.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF17191D)),
                contentAlignment = Alignment.Center
            ) {
                if (item.isVideo) {
                    VideoThumbnail(item.uri)
                } else {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx -> ImageView(ctx).apply {
                            scaleType = ImageView.ScaleType.FIT_CENTER
                            setBackgroundColor(AndroidColor.BLACK)
                        } },
                        update = { it.setImageURI(item.uri) }
                    )
                }
            }
            Text(item.name, color = Color(0xFF30343A), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.padding(top = 7.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Tutup pratinjau",
                    color = Color(0xFF4C5159),
                    fontSize = 11.sp,
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(9.dp))
                        .background(Color(0xFFEEF0F2)).clickable { selected = null }
                        .padding(11.dp)
                )
                Text(
                    "Hapus item",
                    color = Color(0xFFD63D4D),
                    fontSize = 11.sp,
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(9.dp))
                        .background(Color(0xFFFCEDEF)).clickable { deleteTarget = item }
                        .padding(11.dp)
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        when {
            loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Memuat koleksi…", color = Color(0xFF858991), fontSize = 13.sp)
            }
            visibleMedia.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("▧", color = Color(0xFF9DA2AA), fontSize = 34.sp)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (filter == "VIDEO") "Belum ada video FrameMark" else if (filter == "FOTO") "Belum ada foto FrameMark" else "Belum ada media FrameMark",
                        color = Color(0xFF454A52), fontSize = 15.sp, fontWeight = FontWeight.Bold
                    )
                    Text("Foto dan video yang disimpan akan muncul di sini.", color = Color(0xFF858991), fontSize = 11.sp)
                }
            }
            else -> LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(visibleMedia, key = { it.uri.toString() }) { item ->
                    Column(
                        Modifier.clip(RoundedCornerShape(10.dp))
                            .background(Color.White)
                            .clickable { selected = item }
                            .padding(4.dp)
                    ) {
                        Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(7.dp))) {
                            if (item.isVideo) {
                                VideoThumbnail(item.uri)
                            } else {
                                AndroidView(
                                    modifier = Modifier.fillMaxSize(),
                                    factory = { ctx -> ImageView(ctx).apply {
                                        scaleType = ImageView.ScaleType.CENTER_CROP
                                        setBackgroundColor(AndroidColor.LTGRAY)
                                    } },
                                    update = { it.setImageURI(item.uri) }
                                )
                            }
                            if (item.isVideo) {
                                Text(
                                    "VIDEO",
                                    color = Color.White,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.align(Alignment.BottomStart)
                                        .padding(5.dp).background(Color(0xCC08090B), RoundedCornerShape(4.dp))
                                        .padding(horizontal = 5.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Text(item.name, color = Color(0xFF4B5058), fontSize = 9.sp, maxLines = 1, modifier = Modifier.padding(horizontal = 3.dp, vertical = 5.dp))
                    }
                }
            }
        }
    }

    deleteTarget?.let { item ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(if (item.isVideo) "Hapus video?" else "Hapus foto?") },
            text = { Text("Media ini akan dihapus dari galeri perangkat.") },
            confirmButton = {
                Button(onClick = {
                    deleteTarget = null
                    kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch {
                        val deleted = runCatching { context.contentResolver.delete(item.uri, null, null) }.getOrDefault(0)
                        withContext(Dispatchers.Main) {
                            if (deleted > 0) {
                                selected = null
                                refresh++
                            } else Toast.makeText(context, "Media gagal dihapus", Toast.LENGTH_SHORT).show()
                        }
                    }
                }) { Text("Hapus") }
            },
            dismissButton = { Button(onClick = { deleteTarget = null }) { Text("Batal") } }
        )
    }
}

private fun resolveLocationLabel(
    context: android.content.Context,
    gpsResult: String,
    onResult: (String) -> Unit
) {
    val match = Regex("""GPS:\s*(-?\d+(?:\.\d+)?),\s*(-?\d+(?:\.\d+)?)""").find(gpsResult)
    if (match == null) { onResult(gpsResult); return }
    val latitude = match.groupValues[1].toDoubleOrNull()
    val longitude = match.groupValues[2].toDoubleOrNull()
    if (latitude == null || longitude == null || !android.location.Geocoder.isPresent()) {
        onResult(gpsResult)
        return
    }
    Thread {
        val label = try {
            val geocoder = android.location.Geocoder(context, Locale("id", "ID"))
            @Suppress("DEPRECATION")
            val address = geocoder.getFromLocation(latitude, longitude, 1)?.firstOrNull()
            if (address == null) gpsResult else {
                // Indonesian Geocoder hierarchy: subLocality = desa/kelurahan,
                // locality = kecamatan, subAdminArea = kabupaten/kota, adminArea = provinsi.
                val village = address.subLocality
                val rawDistrict = address.locality
                val district = rawDistrict?.let {
                    if (it.startsWith("Kecamatan ", ignoreCase = true)) it else "Kecamatan $it"
                }
                val regency = address.subAdminArea
                val province = address.adminArea
                val parts = listOf(village, district, regency, province)
                    .filterNotNull().map { it.trim() }.filter { it.isNotBlank() }.distinct()
                if (parts.isEmpty()) gpsResult else parts.joinToString(", ")
            }
        } catch (_: Exception) {
            gpsResult
        }
        android.os.Handler(context.mainLooper).post { onResult(label) }
    }.start()
}

private fun requestCurrentLocation(context: android.content.Context, onResult: (String) -> Unit) {
    val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    if (!fine && !coarse) { onResult("Izin lokasi belum diberikan"); return }
    val manager = context.getSystemService(android.content.Context.LOCATION_SERVICE) as LocationManager
    val providers = buildList {
        if (fine && manager.isProviderEnabled(LocationManager.GPS_PROVIDER)) add(LocationManager.GPS_PROVIDER)
        if (manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) add(LocationManager.NETWORK_PROVIDER)
    }
    if (providers.isEmpty()) { onResult("GPS/lokasi perangkat tidak aktif. Aktifkan Lokasi lalu coba lagi."); return }
    var delivered = false
    val listener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            if (delivered) return
            delivered = true
            manager.removeUpdates(this)
            onResult("GPS: %.6f, %.6f".format(Locale.US, location.latitude, location.longitude))
        }
    }
    try {
        val cached = providers.mapNotNull { p -> try { manager.getLastKnownLocation(p) } catch (_: SecurityException) { null } }.maxByOrNull { it.time }
        if (cached != null && System.currentTimeMillis() - cached.time < 120_000L) {
            onResult("GPS: %.6f, %.6f".format(Locale.US, cached.latitude, cached.longitude)); return
        }
        providers.forEach { manager.requestSingleUpdate(it, listener, Looper.getMainLooper()) }
        android.os.Handler(Looper.getMainLooper()).postDelayed({
            if (!delivered) { delivered = true; manager.removeUpdates(listener); onResult("Lokasi belum ditemukan. Pastikan GPS aktif dan coba di area terbuka.") }
        }, 20_000L)
    } catch (error: Exception) {
        manager.removeUpdates(listener)
        onResult("Gagal mengambil lokasi: ${error.message ?: "kesalahan lokasi"}")
    }
}

@Composable
private fun NativeCameraPreview(
    modifier: Modifier = Modifier,
    lensFacing: Int,
    onCameraReady: (Camera, ImageCapture, VideoCapture<Recorder>) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val cameraProviderFuture = remember { ProcessCameraProvider.getInstance(context) }

    // Force a fresh PreviewView and CameraX binding whenever the selected lens changes.
    key(lensFacing) {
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
                        val recorder = Recorder.Builder()
                            .setQualitySelector(QualitySelector.from(Quality.HD))
                            .build()
                        val video = VideoCapture.withOutput(recorder)
                        try {
                            provider.unbindAll()
                            val camera = provider.bindToLifecycle(
                                lifecycleOwner,
                                CameraSelector.Builder().requireLensFacing(lensFacing).build(),
                                preview,
                                capture,
                                video
                            )
                            onCameraReady(camera, capture, video)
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
    }
    DisposableEffect(lifecycleOwner) {
        onDispose { }
    }
}


private fun startFrameMarkRecording(
    context: Context,
    videoCapture: VideoCapture<Recorder>,
    withAudio: Boolean,
    brand: String,
    caption: String,
    locationLine: String,
    watermarkColor: Int,
    watermarkAlpha: Float,
    watermarkScale: Float,
    showDate: Boolean,
    onStarted: (Recording) -> Unit
) {
    val stamp = System.currentTimeMillis()
    val fileName = "FrameMark_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(stamp)) + ".mp4"
    val values = ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
        put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/FrameMark")
        }
    }
    val output = MediaStoreOutputOptions.Builder(
        context.contentResolver,
        MediaStore.Video.Media.EXTERNAL_CONTENT_URI
    ).setContentValues(values).build()

    try {
        var pending = videoCapture.output.prepareRecording(context, output)
        if (withAudio) pending = pending.withAudioEnabled()
        val recording = pending.start(ContextCompat.getMainExecutor(context)) { event ->
            when (event) {
                is androidx.camera.video.VideoRecordEvent.Start -> {
                    android.widget.Toast.makeText(context, "Rekaman dimulai", Toast.LENGTH_SHORT).show()
                }
                is androidx.camera.video.VideoRecordEvent.Finalize -> {
                    if (event.hasError()) {
                        event.outputResults.outputUri.takeIf { it != Uri.EMPTY }?.let {
                            context.contentResolver.delete(it, null, null)
                        }
                        android.widget.Toast.makeText(
                            context,
                            "Gagal menyimpan video: ${event.error}",
                            Toast.LENGTH_LONG
                        ).show()
                    } else {
                        android.widget.Toast.makeText(
                            context,
                            "Video selesai. Menanam watermark...",
                            Toast.LENGTH_SHORT
                        ).show()
                        applyFrameMarkVideoWatermark(
                            context = context,
                            sourceUri = event.outputResults.outputUri,
                            fileName = fileName,
                            brand = brand,
                            caption = caption,
                            locationLine = locationLine,
                            watermarkColor = watermarkColor,
                            watermarkAlpha = watermarkAlpha,
                            watermarkScale = watermarkScale,
                            showDate = showDate
                        )
                    }
                }
            }
        }
        onStarted(recording)
    } catch (error: Exception) {
        Toast.makeText(context, "Tidak dapat memulai video: ${error.message}", Toast.LENGTH_LONG).show()
    }
}


@OptIn(androidx.media3.common.util.UnstableApi::class)
private fun applyFrameMarkVideoWatermark(
    context: Context,
    sourceUri: Uri,
    fileName: String,
    brand: String,
    caption: String,
    locationLine: String,
    watermarkColor: Int,
    watermarkAlpha: Float,
    watermarkScale: Float,
    showDate: Boolean
) {
    val outputFile = java.io.File(context.cacheDir, "wm_${System.currentTimeMillis()}.mp4")
    val overlayBitmap = try {
        val bitmap = android.graphics.Bitmap.createBitmap(1000, 260, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        val scale = watermarkScale.coerceIn(0.65f, 1.6f)
        val textPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = watermarkColor
            alpha = (watermarkAlpha.coerceIn(0.2f, 1f) * 255).toInt()
            textSize = 48f * scale
            typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
            setShadowLayer(3f, 1f, 2f, android.graphics.Color.BLACK)
        }
        val detailPaint = android.graphics.Paint(textPaint).apply {
            textSize = 29f * scale
            typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.NORMAL)
        }
        val dateLine = if (showDate) SimpleDateFormat("dd MMM yyyy • HH:mm", Locale("id", "ID")).format(Date()) else ""
        val lines = listOf(brand.ifBlank { "FRAMEMARK" }, caption, locationLine, dateLine).filter { it.isNotBlank() }
        val maxWidth = lines.maxOfOrNull { line ->
            val p = if (line == lines.firstOrNull()) textPaint else detailPaint
            p.measureText(line)
        } ?: 500f
        val panelWidth = (maxWidth + 64f).coerceIn(360f, 960f)
        val panelHeight = if (lines.size > 2) 220f else 160f
        val panelPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(150, 10, 11, 13)
        }
        canvas.drawRoundRect(0f, 0f, panelWidth, panelHeight, 28f, 28f, panelPaint)
        var y = 62f
        lines.forEachIndexed { index, line ->
            val paint = if (index == 0) textPaint else detailPaint
            canvas.drawText(line.take(90), 28f, y, paint)
            y += if (index == 0) 52f else 40f
        }
        bitmap
    } catch (error: Exception) {
        // Keep the original recording if watermark preparation fails.
        Toast.makeText(context, "Gagal menyiapkan watermark video; video asli tetap disimpan: ${error.message}", Toast.LENGTH_LONG).show()
        return
    }

    val overlaySettings = StaticOverlaySettings.Builder()
        // Apply uniform scaling so the bitmap keeps its intrinsic aspect ratio.
        .setScale(0.72f, 0.72f)
        .setOverlayFrameAnchor(-1f, -1f)
        .setBackgroundFrameAnchor(-0.96f, -0.94f)
        .build()
    val overlay = BitmapOverlay.createStaticBitmapOverlay(overlayBitmap, overlaySettings)
    val overlayEffect = OverlayEffect(listOf(overlay))
    val editedItem = EditedMediaItem.Builder(MediaItem.fromUri(sourceUri))
        .setEffects(Effects(emptyList(), listOf(overlayEffect)))
        .build()
    val transformer = Transformer.Builder(context)
        .setVideoMimeType(MimeTypes.VIDEO_H264)
        .addListener(object : Transformer.Listener {
            override fun onCompleted(composition: Composition, result: ExportResult) {
                try {
                    val values = ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                        put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
                        if (android.os.Build.VERSION.SDK_INT >= 29) {
                            put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/FrameMark")
                            put(MediaStore.Video.Media.IS_PENDING, 1)
                        }
                    }
                    val destination = context.contentResolver.insert(
                        MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values
                    ) ?: throw IllegalStateException("Tidak dapat membuat video hasil")
                    try {
                        if (!outputFile.exists() || outputFile.length() == 0L) {
                            throw IllegalStateException("File hasil watermark tidak ditemukan")
                        }
                        java.io.FileInputStream(outputFile).use { input ->
                            context.contentResolver.openOutputStream(destination)?.use { output ->
                                input.copyTo(output)
                            } ?: throw IllegalStateException("Tidak dapat menulis video hasil")
                        }
                        if (android.os.Build.VERSION.SDK_INT >= 29) {
                            val ready = ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }
                            context.contentResolver.update(destination, ready, null, null)
                        }
                        context.contentResolver.delete(sourceUri, null, null)
                        Toast.makeText(context, "Video + watermark tersimpan di Movies/FrameMark", Toast.LENGTH_LONG).show()
                    } catch (error: Exception) {
                        context.contentResolver.delete(destination, null, null)
                        throw error
                    }
                } catch (error: Exception) {
                    Toast.makeText(context, "Watermark gagal disimpan: ${error.message}", Toast.LENGTH_LONG).show()
                } finally {
                    outputFile.delete()
                    overlayBitmap.recycle()
                }
            }

            override fun onError(composition: Composition, result: ExportResult, exception: androidx.media3.transformer.ExportException) {
                outputFile.delete()
                overlayBitmap.recycle()
                Toast.makeText(context, "Gagal menanam watermark video: ${exception.message}", Toast.LENGTH_LONG).show()
            }
        })
        .build()
    try {
        transformer.start(editedItem, outputFile.absolutePath)
    } catch (error: Exception) {
        outputFile.delete()
        overlayBitmap.recycle()
        Toast.makeText(context, "Tidak dapat memproses watermark video: ${error.message}", Toast.LENGTH_LONG).show()
    }
}

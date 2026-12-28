package com.framemark.app

import android.content.Context
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.VideoCapture
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Owns exactly one CameraX binding and only unbinds the use cases it created.
 *
 * CameraX owns sensor/display rotation and PreviewView applies the matching
 * crop/scale transform. Do not add a second manual preview rotation on top.
 */
internal class CameraXSession(
    context: Context,
    private val lifecycleOwner: LifecycleOwner,
    private val previewView: PreviewView,
    private val lensFacing: Int,
    private val onReady: (Camera, ImageCapture, VideoCapture<Recorder>) -> Unit,
    private val onError: (Throwable) -> Unit
) {
    private val appContext = context.applicationContext
    private val mainExecutor = ContextCompat.getMainExecutor(appContext)
    private val closed = AtomicBoolean(false)

    @Volatile private var provider: ProcessCameraProvider? = null
    @Volatile private var ownedUseCases: Array<androidx.camera.core.UseCase> = emptyArray()

    fun bind() {
        val future = ProcessCameraProvider.getInstance(appContext)
        future.addListener({
            if (closed.get()) return@addListener

            try {
                val cameraProvider = future.get()
                if (closed.get()) return@addListener

                val preview = Preview.Builder().build().also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }
                val imageCapture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .build()
                val recorder = Recorder.Builder()
                    .setQualitySelector(QualitySelector.from(Quality.HD))
                    .build()
                val videoCapture = VideoCapture.withOutput(recorder)
                val useCases = arrayOf(preview, imageCapture, videoCapture)

                // Do not call unbindAll(): it can tear down use cases owned by
                // another screen/component. This session owns only this array.
                val camera = cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.Builder().requireLensFacing(lensFacing).build(),
                    *useCases
                )

                provider = cameraProvider
                ownedUseCases = useCases
                if (closed.get()) {
                    close()
                } else {
                    onReady(camera, imageCapture, videoCapture)
                }
            } catch (error: Throwable) {
                if (!closed.get()) onError(error)
            }
        }, mainExecutor)
    }

    fun close() {
        if (!closed.compareAndSet(false, true)) return
        val cameraProvider = provider
        val useCases = ownedUseCases
        provider = null
        ownedUseCases = emptyArray()
        if (cameraProvider != null && useCases.isNotEmpty()) {
            mainExecutor.execute { cameraProvider.unbind(*useCases) }
        }
    }
}

package com.layfate.tinybit.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.layfate.tinybit.R
import com.layfate.tinybit.audio.Sfx
import com.layfate.tinybit.ui.LocalFeedback
import com.layfate.tinybit.ui.ScanViewModel
import com.layfate.tinybit.ui.components.PixelButton
import com.layfate.tinybit.ui.components.PixelPanel
import com.layfate.tinybit.ui.components.PixelShapeMedium
import com.layfate.tinybit.ui.components.PixelShapeSmall
import com.layfate.tinybit.ui.components.PxIcon
import com.layfate.tinybit.ui.theme.Tiny
import java.io.File

@Composable
fun ScanScreen(scan: ScanViewModel, onClose: () -> Unit, onCaptured: () -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val feedback = LocalFeedback.current
    var granted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    var asked by rememberSaveable { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        granted = it
        asked = true
    }
    LaunchedEffect(Unit) { if (!granted && !asked) permission.launch(Manifest.permission.CAMERA) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scan.processUri(uri)
            onCaptured()
        }
    }
    var flash by rememberSaveable { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val capture = remember {
        ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build()
    }
    LaunchedEffect(flash) { capture.flashMode = if (flash) ImageCapture.FLASH_MODE_ON else ImageCapture.FLASH_MODE_OFF }

    fun shoot() {
        if (busy) return
        busy = true
        feedback.sound(Sfx.Sound.FLIP)
        feedback.buzz()
        val file = File(context.cacheDir, "capture-${System.currentTimeMillis()}.jpg")
        capture.takePicture(
            ImageCapture.OutputFileOptions.Builder(file).build(),
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                    scan.processFile(file)
                    onCaptured()
                }

                override fun onError(exception: ImageCaptureException) {
                    busy = false
                    cameraError = "The camera could not take that photo. Try again or pick one from the gallery."
                    Log.w("TinybitScan", "Capture failed", exception)
                }
            },
        )
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (granted) {
            CameraPreview(capture, owner) { cameraError = it }
            Brackets()
        } else {
            PermissionPanel(
                onAllow = { permission.launch(Manifest.permission.CAMERA) },
                onGallery = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            )
        }

        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundButton(R.drawable.ic_px_close, "Close") { feedback.tap(); onClose() }
            Spacer(Modifier.weight(1f))
            if (granted) {
                RoundButton(if (flash) R.drawable.ic_px_zap else R.drawable.ic_px_zap_off, "Flash", tint = if (flash) Tiny.Gold else Tiny.Text) {
                    feedback.tap()
                    flash = !flash
                }
            }
        }

        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val message = cameraError ?: if (granted) "Fill the frame with one thing" else null
            if (message != null) {
                Text(
                    message, style = MaterialTheme.typography.bodyMedium, color = Tiny.Text, textAlign = TextAlign.Center,
                    modifier = Modifier.clip(PixelShapeSmall).background(Color.Black.copy(alpha = 0.55f)).padding(horizontal = 12.dp, vertical = 6.dp),
                )
                Spacer(Modifier.height(20.dp))
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 32.dp), verticalAlignment = Alignment.CenterVertically) {
                RoundButton(R.drawable.ic_px_image, "Gallery", size = 56) {
                    feedback.tap()
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    if (granted) Shutter(busy) { shoot() }
                }
                Spacer(Modifier.size(56.dp))
            }
        }
    }
}

@Composable
private fun CameraPreview(capture: ImageCapture, owner: LifecycleOwner, onError: (String) -> Unit) {
    val context = LocalContext.current
    val view = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    DisposableEffect(owner) {
        val future = ProcessCameraProvider.getInstance(context)
        var provider: ProcessCameraProvider? = null
        future.addListener({
            try {
                val p = future.get()
                provider = p
                val preview = Preview.Builder().build().also { it.setSurfaceProvider(view.surfaceProvider) }
                p.unbindAll()
                p.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, capture)
            } catch (e: Exception) {
                Log.w("TinybitScan", "Camera unavailable", e)
                onError("No camera available. Pick a photo from the gallery instead.")
            }
        }, ContextCompat.getMainExecutor(context))
        onDispose { provider?.unbindAll() }
    }
    AndroidView({ view }, Modifier.fillMaxSize())
}

/** Pixel corner brackets around the capture area. */
@Composable
private fun Brackets() {
    Canvas(Modifier.fillMaxSize()) {
        val side = size.width * 0.78f
        val left = (size.width - side) / 2
        val top = size.height * 0.44f - side / 2
        val t = 5.dp.toPx()
        val len = 34.dp.toPx()
        val c = Tiny.Lime
        val shadow = Color.Black.copy(alpha = 0.4f)
        for ((x, y, sx, sy) in listOf(
            Quad(left, top, 1f, 1f), Quad(left + side, top, -1f, 1f),
            Quad(left, top + side, 1f, -1f), Quad(left + side, top + side, -1f, -1f),
        )) {
            for ((color, d) in listOf(shadow to 2.dp.toPx(), c to 0f)) {
                val hx = if (sx > 0) x else x - len
                val vy = if (sy > 0) y else y - len
                drawRect(color, Offset(hx + d, (if (sy > 0) y else y - t) + d), Size(len, t))
                drawRect(color, Offset((if (sx > 0) x else x - t) + d, vy + d), Size(t, len))
            }
        }
    }
}

private data class Quad(val a: Float, val b: Float, val c: Float, val d: Float)

@Composable
private fun Shutter(busy: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(84.dp)
            .clip(PixelShapeMedium)
            .background(Tiny.Text)
            .padding(5.dp)
            .clip(PixelShapeMedium)
            .background(Tiny.Ink)
            .padding(5.dp)
            .clip(PixelShapeMedium)
            .background(if (busy) Tiny.Idle else Tiny.Lime)
            .clickable(enabled = !busy, onClick = onClick)
            .semantics { contentDescription = "Take photo" },
        contentAlignment = Alignment.Center,
    ) {
        PxIcon(R.drawable.ic_px_camera, Tiny.Ink, 30.dp)
    }
}

@Composable
private fun RoundButton(icon: Int, label: String, tint: Color = Tiny.Text, size: Int = 48, onClick: () -> Unit) {
    Box(
        Modifier
            .size(size.dp)
            .clip(PixelShapeSmall)
            .background(Color.Black.copy(alpha = 0.5f))
            .clickable(onClickLabel = label, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        PxIcon(icon, tint, 26.dp)
    }
}

@Composable
private fun PermissionPanel(onAllow: () -> Unit, onGallery: () -> Unit) {
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        PixelPanel(Modifier.fillMaxWidth(), padding = 20.dp) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PxIcon(R.drawable.ic_px_camera, Tiny.Lime, 44.dp)
                Text("Camera access", style = MaterialTheme.typography.titleLarge, color = Tiny.Text)
                Text(
                    "Tinybit needs the camera to turn real things into loot. Photos stay on your phone.",
                    style = MaterialTheme.typography.bodyMedium, color = Tiny.Muted, textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(4.dp))
                PixelButton("Allow camera", onAllow, Modifier.fillMaxWidth(), icon = R.drawable.ic_px_camera)
                PixelButton(
                    "Pick from gallery", onGallery, Modifier.fillMaxWidth(),
                    color = Tiny.Surface2, contentColor = Tiny.Text, shadow = Tiny.LineDark, icon = R.drawable.ic_px_image,
                )
            }
        }
    }
}

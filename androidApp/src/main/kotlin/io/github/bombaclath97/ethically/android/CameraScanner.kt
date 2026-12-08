// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.bombaclath97.ethically.android

import android.Manifest
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.bombaclath97.ethically.shared.resources.Res
import io.github.bombaclath97.ethically.shared.resources.close
import io.github.bombaclath97.ethically.shared.resources.scan_hint
import io.github.bombaclath97.ethically.shared.resources.scan_read
import io.github.bombaclath97.ethically.shared.resources.torch_off
import io.github.bombaclath97.ethically.shared.resources.torch_on
import io.github.bombaclath97.ethically.shared.resources.type_code
import io.github.bombaclath97.ethically.shared.ui.theme.AppIcons
import io.github.bombaclath97.ethically.shared.ui.theme.AppTheme
import io.github.bombaclath97.ethically.shared.ui.theme.Ink
import io.github.bombaclath97.ethically.shared.ui.theme.LightBadge
import io.github.bombaclath97.ethically.shared.ui.theme.LightLevel
import io.github.bombaclath97.ethically.shared.ui.theme.Lime
import io.github.bombaclath97.ethically.shared.ui.theme.VioletRaised
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/** Product barcodes are wide: the viewfinder is a landscape rectangle. */
private const val FRAME_WIDTH_FRACTION = 0.82f
private val FrameMaxWidth = 360.dp
private const val FRAME_ASPECT = 0.58f
private const val FRAME_ABOVE_CENTER = 0.08f
private const val DIM_ALPHA = 0.6f
private const val CHROME_ALPHA = 0.85f
private const val LASER_ALPHA = 0.6f
private const val LASER_MILLIS = 1600
private const val CONFIRM_MILLIS = 450L

private val FrameRadius = 32.dp
private val FrameStroke = 5.dp
private val LaserStroke = 2.dp
private val LaserInset = 14.dp
private val HintGap = 20.dp
private val ChromeButton = 48.dp
private val ReadBadge = 26.dp
private val TypeButtonHeight = 56.dp

/**
 * Full-screen camera scanner: asks for the camera permission, then reports the first barcode read, after a short
 * confirmation (the frame turns green, the phone ticks).
 */
@Composable
fun CameraScanner(
    onResult: (String) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(hasCameraPermission(context)) }
    var denied by rememberSaveable { mutableStateOf(false) }
    var asked by rememberSaveable { mutableStateOf(false) }
    val permission =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
            granted = ok
            denied = !ok
        }
    // Back from the app settings, where it may have been granted.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { granted = hasCameraPermission(context) }
    LaunchedEffect(Unit) {
        if (!granted && !asked) {
            asked = true
            permission.launch(Manifest.permission.CAMERA)
        }
    }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        when {
            granted -> LiveScanner(onResult, onClose)
            denied ->
                PermissionDenied(
                    onAllow = {
                        val activity = context.findActivity()
                        val canAsk =
                            activity != null &&
                                ActivityCompat.shouldShowRequestPermissionRationale(
                                    activity,
                                    Manifest.permission.CAMERA,
                                )
                        // Denied twice: Android no longer shows the dialog, only the app settings can grant it.
                        if (canAsk) permission.launch(Manifest.permission.CAMERA) else openAppSettings(context)
                    },
                    onClose = onClose,
                )
            else -> Unit
        }
    }
}

@Composable
private fun LiveScanner(
    onResult: (String) -> Unit,
    onClose: () -> Unit,
) {
    val view = LocalView.current
    var camera by remember { mutableStateOf<Camera?>(null) }
    var torch by rememberSaveable { mutableStateOf(false) }
    var read by remember { mutableStateOf<String?>(null) }
    val currentOnResult by rememberUpdatedState(onResult)
    val hasFlash = camera?.cameraInfo?.hasFlashUnit() == true

    LaunchedEffect(camera, torch) { camera?.cameraControl?.enableTorch(torch) }
    LaunchedEffect(read) {
        val code = read ?: return@LaunchedEffect
        view.performHapticFeedback(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.CONFIRM
            } else {
                HapticFeedbackConstants.VIRTUAL_KEY
            },
        )
        delay(CONFIRM_MILLIS)
        currentOnResult(code)
    }

    CameraPreview(onFound = { read = it }, onCamera = { camera = it })
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val frameWidth = minOf(maxWidth * FRAME_WIDTH_FRACTION, FrameMaxWidth)
        val frameHeight = frameWidth * FRAME_ASPECT
        val frameTop = (maxHeight - frameHeight) / 2 - maxHeight * FRAME_ABOVE_CENTER
        Viewfinder(frameWidth, frameHeight, frameTop, success = read != null)
        Column(
            Modifier
                .fillMaxWidth()
                .offset(y = frameTop + frameHeight + HintGap)
                .padding(horizontal = 24.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ScanStatus(read)
        }
    }
    Row(
        Modifier.fillMaxWidth().safeDrawingPadding().padding(12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        if (hasFlash) {
            ChromeButton({ torch = !torch }, active = torch) {
                Icon(
                    if (torch) AppIcons.FlashOn else AppIcons.FlashOff,
                    contentDescription = stringResource(if (torch) Res.string.torch_off else Res.string.torch_on),
                )
            }
        } else {
            Spacer(Modifier.size(ChromeButton))
        }
        ChromeButton(onClose) {
            Icon(AppIcons.Close, contentDescription = stringResource(Res.string.close))
        }
    }
    TypeCodeButton(onClose)
}

/** Typing the code is done in the home screen's search field, which takes barcodes too: this goes back there. */
@Composable
private fun TypeCodeButton(onClose: () -> Unit) {
    Box(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp), contentAlignment = Alignment.BottomCenter) {
        Button(
            onClick = onClose,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = VioletRaised, contentColor = Color.White),
            modifier = Modifier.fillMaxWidth().heightIn(min = TypeButtonHeight),
        ) { Text(stringResource(Res.string.type_code), style = MaterialTheme.typography.labelLarge) }
    }
}

/** Under the frame: what to do, then what was read. */
@Composable
private fun ScanStatus(read: String?) {
    val code = read
    if (code == null) {
        Text(
            stringResource(Res.string.scan_hint),
            color = Color.White,
            style = MaterialTheme.typography.headlineLarge,
            textAlign = TextAlign.Center,
        )
    } else {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LightBadge(LightLevel.POSITIVE, size = ReadBadge)
            Spacer(Modifier.width(10.dp))
            Text(
                stringResource(Res.string.scan_read, code),
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}

/** A round, translucent button over the camera image. */
@Composable
private fun ChromeButton(
    onClick: () -> Unit,
    active: Boolean = false,
    content: @Composable () -> Unit,
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(ChromeButton),
        colors =
            IconButtonDefaults.iconButtonColors(
                containerColor = if (active) Lime else VioletRaised.copy(alpha = CHROME_ALPHA),
                contentColor = if (active) Ink else Color.White,
            ),
        content = content,
    )
}

/** The camera image dimmed around a clear frame, with corner marks and a moving line while it looks. */
@Composable
private fun Viewfinder(
    width: Dp,
    height: Dp,
    top: Dp,
    success: Boolean,
) {
    val markColor = if (success) AppTheme.lights.green.strong else Lime
    val laserColor = Lime
    val sweep by rememberInfiniteTransition(label = "laser").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(LASER_MILLIS, easing = LinearEasing), RepeatMode.Reverse),
        label = "laser",
    )
    Canvas(Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
        val frame = Size(width.toPx(), height.toPx())
        val origin = Offset((size.width - frame.width) / 2, top.toPx())
        val radius = CornerRadius(FrameRadius.toPx())
        drawRect(Ink.copy(alpha = DIM_ALPHA))
        drawRoundRect(Color.Transparent, origin, frame, radius, blendMode = BlendMode.Clear)
        drawRoundRect(markColor, origin, frame, radius, style = Stroke(FrameStroke.toPx()))
        if (!success) {
            val inset = LaserInset.toPx()
            val y = origin.y + inset + (frame.height - 2 * inset) * sweep
            drawLine(
                laserColor.copy(alpha = LASER_ALPHA),
                Offset(origin.x + inset, y),
                Offset(origin.x + frame.width - inset, y),
                LaserStroke.toPx(),
                StrokeCap.Round,
            )
        }
    }
}

@Composable
private fun CameraPreview(
    onFound: (String) -> Unit,
    onCamera: (Camera) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnFound by rememberUpdatedState(onFound)
    val analysisThread = remember { Executors.newSingleThreadExecutor() }
    val done = remember { AtomicBoolean(false) }
    DisposableEffect(Unit) {
        onDispose {
            ProcessCameraProvider.getInstance(context).get().unbindAll()
            analysisThread.shutdown()
        }
    }
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            val view = PreviewView(ctx)
            val main = ContextCompat.getMainExecutor(ctx)
            val providerFuture = ProcessCameraProvider.getInstance(ctx)
            providerFuture.addListener({
                val preview = Preview.Builder().build().also { it.surfaceProvider = view.surfaceProvider }
                val analysis =
                    ImageAnalysis
                        .Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()
                analysis.setAnalyzer(
                    analysisThread,
                    BarcodeAnalyzer { code ->
                        // Report once: frames keep coming while the UI confirms and switches screen.
                        if (done.compareAndSet(false, true)) main.execute { currentOnFound(code) }
                    },
                )
                providerFuture.get().apply {
                    unbindAll()
                    onCamera(bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis))
                }
            }, main)
            view
        },
    )
}

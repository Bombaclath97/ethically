package org.chifinanzi.android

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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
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
import kotlinx.coroutines.delay
import org.chifinanzi.shared.resources.Res
import org.chifinanzi.shared.resources.close
import org.chifinanzi.shared.resources.scan_hint
import org.chifinanzi.shared.resources.scan_read
import org.chifinanzi.shared.resources.torch_off
import org.chifinanzi.shared.resources.torch_on
import org.chifinanzi.shared.ui.theme.AppIcons
import org.chifinanzi.shared.ui.theme.AppTheme
import org.chifinanzi.shared.ui.theme.LightBadge
import org.chifinanzi.shared.ui.theme.LightLevel
import org.jetbrains.compose.resources.stringResource
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/** Product barcodes are wide: the viewfinder is a landscape rectangle. */
private const val FRAME_WIDTH_FRACTION = 0.82f
private val FrameMaxWidth = 360.dp
private const val FRAME_ASPECT = 0.58f
private const val FRAME_ABOVE_CENTER = 0.08f
private const val DIM_ALPHA = 0.6f
private const val CHROME_ALPHA = 0.45f
private const val LASER_ALPHA = 0.85f
private const val LASER_MILLIS = 1600
private const val CONFIRM_MILLIS = 450L
private const val ARC_LEFT = 180f
private const val ARC_QUARTER = 90f

/** Light indigo: visible on any camera image, in both themes, and not a traffic-light color. */
private val Laser = Color(0xFFBFC2FF)
private val FrameRadius = 18.dp
private val CornerLength = 34.dp
private val CornerStroke = 5.dp
private val LaserStroke = 2.dp
private val LaserInset = 14.dp
private val HintGap = 20.dp
private val ChromeButton = 48.dp
private val ReadBadge = 26.dp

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
        ChromeButton(onClose) {
            Icon(AppIcons.Close, contentDescription = stringResource(Res.string.close))
        }
        if (hasFlash) {
            ChromeButton({ torch = !torch }, active = torch) {
                Icon(
                    if (torch) AppIcons.FlashOn else AppIcons.FlashOff,
                    contentDescription = stringResource(if (torch) Res.string.torch_off else Res.string.torch_on),
                )
            }
        }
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
            style = MaterialTheme.typography.titleMedium,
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
                containerColor = if (active) Color.White else Color.Black.copy(alpha = CHROME_ALPHA),
                contentColor = if (active) Color.Black else Color.White,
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
    val markColor = if (success) AppTheme.lights.green.strong else Color.White
    val laserColor = Laser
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
        drawRect(Color.Black.copy(alpha = DIM_ALPHA))
        drawRoundRect(Color.Transparent, origin, frame, radius, blendMode = BlendMode.Clear)
        drawCorners(origin, frame, markColor)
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

private fun DrawScope.drawCorners(
    origin: Offset,
    frame: Size,
    color: Color,
) {
    val l = CornerLength.toPx()
    val r = FrameRadius.toPx()
    val stroke = Stroke(CornerStroke.toPx(), cap = StrokeCap.Round)
    // One corner mark (top-left), following the frame's rounded corner; mirrored for the other three.
    val mark =
        Path().apply {
            moveTo(0f, l)
            lineTo(0f, r)
            arcTo(Rect(0f, 0f, 2 * r, 2 * r), ARC_LEFT, ARC_QUARTER, forceMoveTo = false)
            lineTo(l, 0f)
        }
    listOf(
        Triple(origin, 1f, 1f),
        Triple(Offset(origin.x + frame.width, origin.y), -1f, 1f),
        Triple(Offset(origin.x, origin.y + frame.height), 1f, -1f),
        Triple(Offset(origin.x + frame.width, origin.y + frame.height), -1f, -1f),
    ).forEach { (corner, sx, sy) ->
        withTransform({
            translate(corner.x, corner.y)
            scale(sx, sy, pivot = Offset.Zero)
        }) { drawPath(mark, color, style = stroke) }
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

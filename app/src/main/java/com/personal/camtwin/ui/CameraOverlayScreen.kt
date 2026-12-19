package com.personal.camtwin.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.provider.Settings
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.personal.camtwin.R
import com.personal.camtwin.capture.CameraEngine
import com.personal.camtwin.capture.CountdownPhase
import com.personal.camtwin.capture.CountdownStateMachine
import com.personal.camtwin.capture.NotEnoughMemoryException
import com.personal.camtwin.capture.PoseAnalyzer
import com.personal.camtwin.capture.RoiColor
import com.personal.camtwin.capture.RoiStatus
import com.personal.camtwin.ui.components.BubbleButton
import com.personal.camtwin.ui.components.CountdownBubble
import com.personal.camtwin.ui.components.SimilarityBubble
import com.personal.camtwin.ui.components.toColor
import com.personal.camtwin.vision.Roi
import com.personal.camtwin.vision.Silhouette
import com.personal.camtwin.vision.SilhouetteParams
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

// silhouettes[i] corresponde a rois[i]; reference ya va orientada por EXIF
class CameraSession(
    val reference: Bitmap,
    val rois: List<Roi>,
    val silhouettes: List<Silhouette?>,
    val params: SilhouetteParams,
)

@Composable
fun CameraRoute(session: CameraSession, onCaptured: (ByteArray) -> Int, onBack: () -> Unit) {
    val context = LocalContext.current
    fun isGranted() = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    var granted by remember { mutableStateOf(isGranted()) }
    val launcher = rememberLauncherForActivityResult(RequestPermission()) { granted = it }
    LaunchedEffect(Unit) { if (!granted) launcher.launch(Manifest.permission.CAMERA) }
    // Al volver de Ajustes el permiso puede haber cambiado
    LifecycleResumeEffect(Unit) {
        granted = isGranted()
        onPauseOrDispose {}
    }
    if (granted) {
        CameraOverlayScreen(session, onCaptured, onBack)
    } else {
        PermissionScreen(
            onRequest = { launcher.launch(Manifest.permission.CAMERA) },
            onOpenSettings = {
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
                )
            },
            onBack = onBack,
        )
    }
}

@Composable
private fun PermissionScreen(onRequest: () -> Unit, onOpenSettings: () -> Unit, onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        FilledTonalIconButton(onClick = onBack, modifier = Modifier.size(56.dp)) {
            Icon(painterResource(R.drawable.ic_back), contentDescription = stringResource(R.string.camera_back))
        }
        Spacer(Modifier.weight(1f))
        Text(stringResource(R.string.permission_title), style = MaterialTheme.typography.headlineSmall)
        Text(
            stringResource(R.string.permission_body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.weight(1f))
        BubbleButton(onClick = onRequest, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.permission_grant))
        }
        // Si el usuario marcó "no volver a preguntar", el diálogo ya no aparece
        TextButton(onClick = onOpenSettings, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.permission_settings))
        }
    }
}

@Composable
fun CameraOverlayScreen(session: CameraSession, onCaptured: (ByteArray) -> Int, onBack: () -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var front by rememberSaveable { mutableStateOf(false) }
    var duration by rememberSaveable { mutableIntStateOf(3) }

    val engine = remember { CameraEngine(context) }
    val machine = remember { CountdownStateMachine(duration) }
    val analyzer = remember { PoseAnalyzer(session.rois, session.silhouettes, session.params, machine) }
    val previewView = remember { PreviewView(context) }
    DisposableEffect(Unit) {
        onDispose {
            engine.close()
            analyzer.release()
        }
    }
    LaunchedEffect(front) {
        try {
            engine.bind(owner, previewView, front, analyzer)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Sin cámara frontal (o trasera) bindToLifecycle lanza; volver a la otra en vez de cerrar la app
            Log.w("CamTwin", "no se pudo abrir la cámara", e)
            if (front) front = false
        }
    }
    LaunchedEffect(duration) { machine.setDuration(duration) }

    val countdown by analyzer.countdown.collectAsState()
    val outlines by analyzer.outlines.collectAsState()
    val hasBackground by analyzer.hasBackground.collectAsState()

    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val flash = remember { Animatable(0f) }
    var flashCount by remember { mutableIntStateOf(0) }
    var memoryFull by remember { mutableStateOf(false) }
    val errorText = stringResource(R.string.camera_capture_error)

    LaunchedEffect(countdown.phase) {
        if (countdown.phase != CountdownPhase.FIRED) return@LaunchedEffect
        try {
            val total = onCaptured(engine.takeJpeg())
            flashCount++
            // Aparte: reset() cambia la fase y cancelaría este efecto
            scope.launch { snackbar.showSnackbar(context.getString(R.string.camera_captured, total)) }
        } catch (e: NotEnoughMemoryException) {
            // La máquina se queda en FIRED (pausada) hasta que el usuario cierre el aviso
            memoryFull = true
            return@LaunchedEffect
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // JPEG ilegible o fallo de CameraX: avisar sin cerrar la app y perder las fotos en RAM
            Log.w("CamTwin", "captura fallida", e)
            scope.launch { snackbar.showSnackbar(errorText) }
        }
        machine.reset()
    }
    LaunchedEffect(flashCount) {
        if (flashCount == 0) return@LaunchedEffect
        flash.snapTo(0.85f)
        flash.animateTo(0f, tween(300))
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerLowest)) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .statusBarsPadding(),
            contentAlignment = Alignment.Center,
        ) {
            // Misma proporción que la foto: así los ROIs normalizados caen igual que en el setup
            Box(Modifier.aspectRatio(session.reference.width.toFloat() / session.reference.height)) {
                AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
                GuideOverlay(session, countdown.rois.associateBy({ it.id }, { it.color }), outlines)
                SimilarityBubbles(session.rois, countdown.rois.associateBy { it.id })
                CountdownOverlay(
                    visible = countdown.phase == CountdownPhase.COUNTING || countdown.phase == CountdownPhase.GRACE,
                    seconds = countdown.secondsLeft,
                    modifier = Modifier.align(Alignment.Center),
                )
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = flash.value }
                        .background(Color.White),
                )
            }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
        }
        CameraControls(
            onToggleCamera = { front = !front },
            duration = duration,
            onDuration = { duration = it },
            hasBackground = hasBackground,
            onBackground = { if (hasBackground) analyzer.clearBackground() else analyzer.captureBackground() },
            onBack = onBack,
        )
    }

    if (memoryFull) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text(stringResource(R.string.camera_memory_title)) },
            text = { Text(stringResource(R.string.camera_memory_body)) },
            confirmButton = {
                TextButton(onClick = {
                    memoryFull = false
                    machine.reset()
                }) { Text(stringResource(R.string.camera_memory_ok)) }
            },
        )
    }
}

// Fuera de la Column para que AnimatedVisibility no tome el ColumnScope implícito
@Composable
private fun CountdownOverlay(visible: Boolean, seconds: Int, modifier: Modifier) {
    AnimatedVisibility(visible, modifier, enter = scaleIn() + fadeIn(), exit = scaleOut() + fadeOut()) {
        CountdownBubble(seconds)
    }
}

@Composable
private fun GuideOverlay(session: CameraSession, colors: Map<Int, RoiColor>, outlines: List<FloatArray?>) {
    val description = stringResource(R.string.camera_viewfinder_description, session.rois.size)
    Canvas(Modifier.fillMaxSize().semantics { contentDescription = description }) {
        val area = Rect(Offset.Zero, size)
        session.rois.forEachIndexed { i, roi ->
            val color = (colors[roi.id] ?: RoiColor.RED).toColor()
            val box = Rect(roi.left * size.width, roi.top * size.height, roi.right * size.width, roi.bottom * size.height)
            drawRect(color.copy(alpha = 0.8f), box.topLeft, box.size, style = Stroke(width = 2.dp.toPx()))
            session.silhouettes[i]?.outline?.toPath(area)?.let {
                drawPath(it, color.copy(alpha = 0.18f))
                drawPath(it, color.copy(alpha = 0.7f), style = Stroke(width = 3.dp.toPx()))
            }
            outlines.getOrNull(i)?.toPath(area)?.let {
                drawPath(it, Color.White.copy(alpha = 0.45f), style = Stroke(width = 1.5.dp.toPx()))
            }
        }
    }
}

@Composable
private fun SimilarityBubbles(rois: List<Roi>, statuses: Map<Int, RoiStatus>) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        rois.forEach { roi ->
            val status = statuses[roi.id]
            // Esquina superior izquierda dentro del ROI para que nunca se salga del visor
            with(density) {
                SimilarityBubble(
                    percent = status?.percent ?: 0,
                    state = status?.color ?: RoiColor.RED,
                    modifier = Modifier
                        .offset(x = (roi.left * constraints.maxWidth).toDp(), y = (roi.top * constraints.maxHeight).toDp())
                        .padding(6.dp),
                )
            }
        }
    }
}

@Composable
private fun CameraControls(
    onToggleCamera: () -> Unit,
    duration: Int,
    onDuration: (Int) -> Unit,
    hasBackground: Boolean,
    onBackground: () -> Unit,
    onBack: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        tonalElevation = 2.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.camera_duration),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.width(64.dp),
                )
                CountdownStateMachine.DURATIONS.sorted().forEach { s ->
                    FilterChip(
                        selected = s == duration,
                        onClick = { onDuration(s) },
                        label = { Text(stringResource(R.string.camera_duration_option, s), textAlign = TextAlign.Center) },
                        shape = CircleShape,
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilledTonalIconButton(onClick = onBack, modifier = Modifier.size(56.dp)) {
                    Icon(painterResource(R.drawable.ic_back), contentDescription = stringResource(R.string.camera_back))
                }
                FilledTonalIconButton(onClick = onToggleCamera, modifier = Modifier.size(56.dp)) {
                    Icon(painterResource(R.drawable.ic_switch_camera), contentDescription = stringResource(R.string.camera_switch))
                }
                // El texto cambia con el estado para no depender solo del color
                FilterChip(
                    selected = hasBackground,
                    onClick = onBackground,
                    label = {
                        Text(stringResource(if (hasBackground) R.string.camera_background_clear else R.string.camera_background_capture))
                    },
                    leadingIcon = { Icon(painterResource(R.drawable.ic_background), contentDescription = null) },
                    shape = CircleShape,
                    modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                )
            }
        }
    }
}

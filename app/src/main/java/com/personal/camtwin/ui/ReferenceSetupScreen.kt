package com.personal.camtwin.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.rememberSliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import com.personal.camtwin.R
import com.personal.camtwin.ui.components.BubbleButton
import com.personal.camtwin.ui.theme.CamTwinTheme
import com.personal.camtwin.vision.ReferenceSilhouettes
import com.personal.camtwin.vision.Roi
import com.personal.camtwin.vision.Silhouette
import com.personal.camtwin.vision.SilhouetteParams
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withContext

// Recuadros normalizados [0,1] respecto a la foto; se guardan como floats planos para sobrevivir a la rotación
private val RoiListSaver = listSaver<List<Rect>, Float>(
    save = { list -> list.flatMap { listOf(it.left, it.top, it.right, it.bottom) } },
    restore = { flat -> flat.chunked(4) { Rect(it[0], it[1], it[2], it[3]) } },
)

private const val MIN_ROI_SIDE = 0.03f

// Siluetas calculadas para unos recuadros y parámetros concretos, para no mezclar resultados viejos
private class Extraction(val rects: List<Rect>, val params: SilhouetteParams, val silhouettes: List<Silhouette?>)

fun List<Rect>.toRois() = mapIndexed { i, r -> Roi(i, r.left, r.top, r.right, r.bottom) }

@Composable
fun ReferenceSetupScreen(onContinue: (CameraSession) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var uri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var rois by rememberSaveable(stateSaver = RoiListSaver) { mutableStateOf(emptyList()) }
    var selected by rememberSaveable { mutableIntStateOf(-1) }
    var sensitivity by rememberSaveable { mutableFloatStateOf(0.5f) }
    var smoothing by rememberSaveable { mutableFloatStateOf(0.5f) }
    val params = SilhouetteParams.fromSliders(sensitivity, smoothing)

    val picker = rememberLauncherForActivityResult(PickVisualMedia()) { picked ->
        if (picked != null) {
            uri = picked
            rois = emptyList()
            selected = -1
        }
    }
    val pickPhoto = { picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) }

    val image by produceState<Result<Bitmap>?>(null, uri) {
        value = uri?.let { u -> withContext(Dispatchers.IO) { runCatching { decodeReference(context, u) } } }
    }
    val bitmap = image?.getOrNull()
    val imageBitmap = remember(bitmap) { bitmap?.asImageBitmap() }

    var extraction by remember { mutableStateOf<Extraction?>(null) }
    LaunchedEffect(bitmap) {
        extraction = null
        if (bitmap == null) return@LaunchedEffect
        snapshotFlow { rois to SilhouetteParams.fromSliders(sensitivity, smoothing) }.collectLatest { (rects, p) ->
            // Pausa corta: al arrastrar el slider solo se calcula el último valor
            delay(60)
            extraction = Extraction(rects, p, withContext(Dispatchers.Default) { ReferenceSilhouettes.extract(bitmap, rects.toRois(), p) })
        }
    }
    val current = extraction?.takeIf { it.rects == rois && it.params == params }
    val missingSilhouette = current != null && current.silhouettes.any { it == null }

    Scaffold(
        modifier = modifier,
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                tonalElevation = 2.dp,
            ) {
                Column(
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (uri != null) {
                        LabeledSlider(stringResource(R.string.setup_sensitivity), sensitivity) { sensitivity = it }
                        LabeledSlider(stringResource(R.string.setup_smoothing), smoothing) { smoothing = it }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (uri == null) {
                            BubbleButton(onClick = pickPhoto, modifier = Modifier.fillMaxWidth()) {
                                Icon(painterResource(R.drawable.ic_photo), contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.setup_pick_photo))
                            }
                        } else {
                            FilledTonalIconButton(onClick = pickPhoto, modifier = Modifier.size(56.dp)) {
                                Icon(
                                    painterResource(R.drawable.ic_photo),
                                    contentDescription = stringResource(R.string.setup_change_photo),
                                )
                            }
                            FilledTonalIconButton(
                                onClick = {
                                    rois = rois.filterIndexed { i, _ -> i != selected }
                                    selected = -1
                                },
                                enabled = selected in rois.indices,
                                modifier = Modifier.size(56.dp),
                            ) {
                                Icon(
                                    painterResource(R.drawable.ic_delete),
                                    contentDescription = stringResource(R.string.setup_delete_roi),
                                )
                            }
                            BubbleButton(
                                onClick = {
                                    if (bitmap != null && current != null) {
                                        onContinue(CameraSession(bitmap, rois.toRois(), current.silhouettes, current.params))
                                    }
                                },
                                // Sin silueta en algún recuadro la cuenta nunca arrancaría
                                enabled = rois.isNotEmpty() && current != null && !missingSilhouette,
                                modifier = Modifier.weight(1f),
                            ) { Text(stringResource(R.string.setup_continue)) }
                        }
                    }
                }
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val result = image
            Text(
                text = when {
                    uri == null -> stringResource(R.string.setup_hint_pick)
                    result?.isFailure == true -> stringResource(R.string.setup_load_error)
                    missingSilhouette -> stringResource(R.string.setup_missing_silhouette)
                    else -> stringResource(R.string.setup_hint_draw)
                },
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                imageBitmap?.let { img ->
                    RoiEditor(
                        image = img,
                        rois = rois,
                        // Mientras recalcula se mantienen los contornos anteriores si los recuadros no cambiaron
                        outlines = extraction?.takeIf { it.rects == rois }?.silhouettes?.map { it?.outline }.orEmpty(),
                        selected = selected,
                        onRoisChange = { rois = it },
                        onSelect = { selected = it },
                    )
                }
            }
        }
    }
}

@Composable
private fun LabeledSlider(label: String, value: Float, onValueChange: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(104.dp))
        // El valor guardado solo siembra el estado; tras rotar se recrea desde rememberSaveable
        val state = rememberSliderState(value = value)
        Slider(state = state, onValueChange = { state.value = it; onValueChange(it) }, modifier = Modifier.weight(1f))
    }
}

@Composable
fun RoiEditor(
    image: ImageBitmap,
    rois: List<Rect>,
    selected: Int,
    onRoisChange: (List<Rect>) -> Unit,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    outlines: List<FloatArray?> = emptyList(),
) {
    val accent = MaterialTheme.colorScheme.primary
    val labelColor = MaterialTheme.colorScheme.onPrimary
    val measurer = rememberTextMeasurer()
    var draft by remember { mutableStateOf<Rect?>(null) }
    // Los gestos viven en corrutinas largas: leen la lista actual sin reiniciarse
    val currentRois by rememberUpdatedState(rois)
    val description = stringResource(R.string.setup_canvas_description, rois.size)

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .semantics { contentDescription = description }
            .pointerInput(image) {
                detectTapGestures { tap ->
                    val p = fitRect(size.toSize(), image).normalize(tap)
                    onSelect(currentRois.indexOfLast { it.contains(p) })
                }
            }
            .pointerInput(image) {
                var start = Offset.Zero
                detectDragGestures(
                    onDragStart = { start = fitRect(size.toSize(), image).normalize(it) },
                    onDrag = { change, _ ->
                        val end = fitRect(size.toSize(), image).normalize(change.position)
                        draft = Rect(
                            minOf(start.x, end.x), minOf(start.y, end.y),
                            maxOf(start.x, end.x), maxOf(start.y, end.y),
                        )
                    },
                    onDragEnd = {
                        draft?.takeIf { it.width >= MIN_ROI_SIDE && it.height >= MIN_ROI_SIDE }?.let {
                            onRoisChange(currentRois + it)
                            onSelect(currentRois.size)
                        }
                        draft = null
                    },
                    onDragCancel = { draft = null },
                )
            },
    ) {
        val img = fitRect(size, image)
        drawImage(
            image,
            dstOffset = IntOffset(img.left.toInt(), img.top.toInt()),
            dstSize = IntSize(img.width.toInt(), img.height.toInt()),
        )
        outlines.forEach { outline ->
            if (outline == null) return@forEach
            val path = outline.toPath(img)
            drawPath(path, accent.copy(alpha = 0.3f))
            drawPath(path, Color.White, style = Stroke(width = 2.dp.toPx()))
        }
        rois.forEachIndexed { i, roi ->
            val r = img.denormalize(roi)
            val isSelected = i == selected
            if (isSelected) drawRect(accent.copy(alpha = 0.22f), r.topLeft, r.size)
            drawRect(accent, r.topLeft, r.size, style = Stroke(width = (if (isSelected) 4 else 2).dp.toPx()))
            drawText(
                measurer,
                "ROI_${i + 1}",
                topLeft = r.topLeft + Offset(4.dp.toPx(), 4.dp.toPx()),
                style = TextStyle(color = labelColor, background = accent, fontSize = 13.sp, fontWeight = FontWeight.Bold),
            )
        }
        draft?.let {
            val r = img.denormalize(it)
            drawRect(Color.White, r.topLeft, r.size, style = Stroke(width = 2.dp.toPx()))
        }
    }
}

// Rectángulo donde cabe la foto centrada sin recortar (equivalente a ContentScale.Fit)
private fun fitRect(container: Size, image: ImageBitmap): Rect {
    val scale = minOf(container.width / image.width, container.height / image.height)
    val w = image.width * scale
    val h = image.height * scale
    val left = (container.width - w) / 2
    val top = (container.height - h) / 2
    return Rect(left, top, left + w, top + h)
}

private fun Rect.normalize(p: Offset) = Offset(
    ((p.x - left) / width).coerceIn(0f, 1f),
    ((p.y - top) / height).coerceIn(0f, 1f),
)

private fun Rect.denormalize(n: Rect) = Rect(
    left + n.left * width, top + n.top * height,
    left + n.right * width, top + n.bottom * height,
)

// outline: x,y intercalados normalizados a la foto o al visor; area es donde se dibuja
fun FloatArray.toPath(area: Rect) = Path().apply {
    for (i in 0 until size / 2) {
        val x = area.left + this@toPath[2 * i] * area.width
        val y = area.top + this@toPath[2 * i + 1] * area.height
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

private const val MAX_SIDE = 2048

// Reduce la foto para pantalla y aplica la orientación EXIF que BitmapFactory ignora
private fun decodeReference(context: Context, uri: Uri): Bitmap {
    val resolver = context.contentResolver
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, bounds) }
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > MAX_SIDE) sample *= 2
    val raw = resolver.openInputStream(uri).use {
        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
    } ?: error("Imagen no decodificable")
    val orientation = resolver.openInputStream(uri)?.use {
        ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
    } ?: ExifInterface.ORIENTATION_NORMAL
    val matrix = Matrix()
    when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
        ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
        ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(270f)
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.setScale(1f, -1f)
        ExifInterface.ORIENTATION_TRANSPOSE -> { matrix.setRotate(90f); matrix.postScale(-1f, 1f) }
        ExifInterface.ORIENTATION_TRANSVERSE -> { matrix.setRotate(-90f); matrix.postScale(-1f, 1f) }
    }
    return if (matrix.isIdentity) raw else Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
}

@Preview(showBackground = true, backgroundColor = 0xFF0E0F13, widthDp = 360, heightDp = 720)
@Composable
private fun ReferenceSetupScreenPreview() {
    CamTwinTheme { ReferenceSetupScreen(onContinue = {}) }
}

@Preview(showBackground = true, backgroundColor = 0xFF0E0F13, widthDp = 360, heightDp = 480)
@Composable
private fun RoiEditorPreview() {
    CamTwinTheme {
        RoiEditor(
            image = ImageBitmap(300, 400),
            rois = listOf(Rect(0.1f, 0.2f, 0.45f, 0.9f), Rect(0.55f, 0.25f, 0.9f, 0.95f)),
            selected = 1,
            onRoisChange = {},
            onSelect = {},
        )
    }
}

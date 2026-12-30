package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.Healing
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.SmartBgSession
import com.example.model.SpriteCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private enum class BgTouchTool { RESTORE, WAND, ERASE }

@Composable
fun ImageImportDialog(
    title: String,
    session: SmartBgSession,
    defaultAutoRemoveBg: Boolean,
    defaultTargetSize: Int,
    maxBase64Length: Int,
    onDismiss: () -> Unit,
    onConfirm: (base64: String, width: Int, height: Int) -> Unit
) {
    val scope = rememberCoroutineScope()

    // Automatically turn auto-removal off if the file already has a transparent background
    var autoRemoveBg by remember(session) {
        mutableStateOf(defaultAutoRemoveBg && !session.hasTransparentBorder)
    }
    var protectEdges by remember(session) { mutableStateOf(true) }
    var tolerance by remember(session) { mutableIntStateOf(SpriteCodec.DEFAULT_BG_TOLERANCE) }
    var trimAndCenter by remember(session) { mutableStateOf(defaultAutoRemoveBg) }
    var targetSize by remember(session) { mutableIntStateOf(defaultTargetSize) }
    var activeTool by remember(session) { mutableStateOf(BgTouchTool.RESTORE) }
    var brushRadiusPx by remember(session) {
        mutableIntStateOf((maxOf(session.width, session.height) / 28).coerceIn(2, 14))
    }
    var showOriginal by remember { mutableStateOf(false) }
    var maskRevision by remember { mutableIntStateOf(0) }
    var isExporting by remember { mutableStateOf(false) }

    val originalBitmap: ImageBitmap = remember(session) {
        val bmp = android.graphics.Bitmap.createBitmap(
            session.width,
            session.height,
            android.graphics.Bitmap.Config.ARGB_8888
        )
        bmp.setPixels(session.originalPixels, 0, session.width, 0, 0, session.width, session.height)
        bmp.asImageBitmap()
    }

    var previewBitmap by remember(session) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(session, autoRemoveBg, tolerance, protectEdges, maskRevision) {
        val computed = withContext(Dispatchers.Default) {
            session.buildPreviewBitmap(autoRemoveBg, tolerance, protectEdges).asImageBitmap()
        }
        previewBitmap = computed
    }

    val brushScaleBase = remember(session) { maxOf(session.width, session.height) }
    val smallBrush = (brushScaleBase / 48).coerceIn(1, 8)
    val medBrush = (brushScaleBase / 26).coerceIn(2, 16)
    val largeBrush = (brushScaleBase / 14).coerceIn(4, 28)

    fun mapOffsetToImage(offset: Offset, canvasW: Float, canvasH: Float): Pair<Int, Int>? {
        if (canvasW <= 0f || canvasH <= 0f) return null
        val scale = minOf(canvasW / session.width.toFloat(), canvasH / session.height.toFloat())
        val drawW = session.width * scale
        val drawH = session.height * scale
        val ox = (canvasW - drawW) / 2f
        val oy = (canvasH - drawH) / 2f
        val ix = ((offset.x - ox) / scale).toInt()
        val iy = ((offset.y - oy) / scale).toInt()
        if (ix !in 0 until session.width || iy !in 0 until session.height) return null
        return ix to iy
    }

    Dialog(
        onDismissRequest = { if (!isExporting) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .heightIn(max = 760.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(14.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Original: ${session.width}×${session.height} px" +
                                if (session.hasTransparentBorder) " · Ya tiene transparencia" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = { showOriginal = !showOriginal }) {
                        Icon(
                            Icons.Rounded.Compare,
                            contentDescription = if (showOriginal) "Ver recorte" else "Ver original",
                            tint = if (showOriginal) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Live checkerboard preview + interactive restore/wand/erase canvas
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(250.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.5.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                        .background(Color(0xFF1A2220))
                        .testTag("bg_preview_canvas"),
                    contentAlignment = Alignment.Center
                ) {
                    val activeBmp = if (showOriginal) originalBitmap else (previewBitmap ?: originalBitmap)
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(session, activeTool, tolerance, brushRadiusPx, showOriginal) {
                                detectTapGestures { offset ->
                                    if (showOriginal) return@detectTapGestures
                                    val pt = mapOffsetToImage(offset, size.width.toFloat(), size.height.toFloat()) ?: return@detectTapGestures
                                    when (activeTool) {
                                        BgTouchTool.RESTORE -> session.applyBrush(pt.first, pt.second, brushRadiusPx, protect = true)
                                        BgTouchTool.ERASE -> session.applyBrush(pt.first, pt.second, brushRadiusPx, protect = false)
                                        BgTouchTool.WAND -> session.magicEraseAt(pt.first, pt.second, tolerance.coerceAtLeast(10))
                                    }
                                    maskRevision++
                                }
                            }
                            .pointerInput(session, activeTool, brushRadiusPx, showOriginal) {
                                detectDragGestures(
                                    onDrag = { change, _ ->
                                        if (showOriginal || activeTool == BgTouchTool.WAND) return@detectDragGestures
                                        change.consume()
                                        val pt = mapOffsetToImage(change.position, size.width.toFloat(), size.height.toFloat()) ?: return@detectDragGestures
                                        session.applyBrush(
                                            pt.first,
                                            pt.second,
                                            brushRadiusPx,
                                            protect = activeTool == BgTouchTool.RESTORE
                                        )
                                        maskRevision++
                                    }
                                )
                            }
                    ) {
                        // Draw light/dark checkerboard so missing body parts are super easy to spot
                        val cell = 18f
                        val cols = (size.width / cell).toInt() + 1
                        val rows = (size.height / cell).toInt() + 1
                        for (r in 0 until rows) {
                            for (c in 0 until cols) {
                                val clr = if ((r + c) % 2 == 0) Color(0xFF283330) else Color(0xFF394743)
                                drawRect(clr, Offset(c * cell, r * cell), Size(cell + 0.5f, cell + 0.5f))
                            }
                        }
                        val scale = minOf(size.width / session.width.toFloat(), size.height / session.height.toFloat())
                        val dw = (session.width * scale).roundToInt().coerceAtLeast(1)
                        val dh = (session.height * scale).roundToInt().coerceAtLeast(1)
                        val ox = ((size.width - dw) / 2f).roundToInt()
                        val oy = ((size.height - dh) / 2f).roundToInt()
                        drawImage(
                            image = activeBmp,
                            dstOffset = IntOffset(ox, oy),
                            dstSize = IntSize(dw, dh),
                            filterQuality = if (maxOf(session.width, session.height) <= 128) FilterQuality.None else FilterQuality.Low
                        )
                    }

                    // Mode indicator pill
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color.Black.copy(alpha = 0.62f),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                    ) {
                        Text(
                            text = when {
                                showOriginal -> "ORIGINAL"
                                activeTool == BgTouchTool.RESTORE -> "Toca o desliza para RESTAURAR cuerpo"
                                activeTool == BgTouchTool.WAND -> "Toca un parche de fondo para quitarlo"
                                else -> "Toca o desliza para BORRAR píxeles"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                // Touch correction tools
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = activeTool == BgTouchTool.RESTORE,
                        onClick = { activeTool = BgTouchTool.RESTORE; showOriginal = false },
                        leadingIcon = { Icon(Icons.Rounded.Healing, null, Modifier.size(16.dp)) },
                        label = { Text("Restaurar") }
                    )
                    FilterChip(
                        selected = activeTool == BgTouchTool.WAND,
                        onClick = { activeTool = BgTouchTool.WAND; showOriginal = false },
                        leadingIcon = { Icon(Icons.Rounded.AutoFixHigh, null, Modifier.size(16.dp)) },
                        label = { Text("Varita") }
                    )
                    FilterChip(
                        selected = activeTool == BgTouchTool.ERASE,
                        onClick = { activeTool = BgTouchTool.ERASE; showOriginal = false },
                        leadingIcon = { Icon(Icons.Rounded.CleaningServices, null, Modifier.size(16.dp)) },
                        label = { Text("Borrador") }
                    )
                    TextButton(
                        onClick = {
                            session.clearManualEdits()
                            maskRevision++
                        }
                    ) {
                        Icon(Icons.Rounded.RestartAlt, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(2.dp))
                        Text("Reiniciar", style = MaterialTheme.typography.labelSmall)
                    }
                }

                if (activeTool != BgTouchTool.WAND) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("Pincel:", style = MaterialTheme.typography.labelSmall)
                        listOf(smallBrush to "Fino", medBrush to "Medio", largeBrush to "Grueso").forEach { (r, label) ->
                            FilterChip(
                                selected = brushRadiusPx == r,
                                onClick = { brushRadiusPx = r },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                // Auto background removal toggles
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Quitar fondo automático", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = autoRemoveBg,
                        onCheckedChange = { autoRemoveBg = it }
                    )
                }

                if (autoRemoveBg) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Proteger bordes del cuerpo", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Evita borrar ojos, barriga o ropa clara parecida al fondo",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = protectEdges,
                            onCheckedChange = { protectEdges = it }
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Sensibilidad", style = MaterialTheme.typography.labelLarge)
                            Text("$tolerance", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        }
                        Slider(
                            value = tolerance.toFloat(),
                            onValueChange = { tolerance = it.roundToInt() },
                            valueRange = 0f..80f
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(14 to "Suave", 22 to "Normal", 36 to "Media", 55 to "Fuerte").forEach { (tol, label) ->
                                FilterChip(
                                    selected = tolerance == tol,
                                    onClick = { tolerance = tol },
                                    label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }
                }

                // Trim & Target Resolution (NO 64px cap!)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Recortar bordes y centrar", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = trimAndCenter,
                        onCheckedChange = { trimAndCenter = it }
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Resolución de salida (sin límite bajo)", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SpriteCodec.IMPORT_SIZES.forEach { sizeOpt ->
                            val label = if (sizeOpt == 0) "Original" else "${sizeOpt}px"
                            FilterChip(
                                selected = targetSize == sizeOpt,
                                onClick = { targetSize = sizeOpt },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))

                // Action buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        enabled = !isExporting,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Cancelar")
                    }
                    Button(
                        onClick = {
                            if (isExporting) return@Button
                            isExporting = true
                            scope.launch {
                                val (b64, bmp) = withContext(Dispatchers.Default) {
                                    session.exportBase64(
                                        autoRemoveBg = autoRemoveBg,
                                        tolerance = tolerance,
                                        protectEdges = protectEdges,
                                        trimAndCenter = trimAndCenter,
                                        targetSize = targetSize,
                                        maxBase64Length = maxBase64Length
                                    )
                                }
                                isExporting = false
                                onConfirm(b64, bmp.width, bmp.height)
                            }
                        },
                        enabled = !isExporting,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("confirm_import_button")
                    ) {
                        if (isExporting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Text("Usar imagen")
                        }
                    }
                }
            }
        }
    }
}

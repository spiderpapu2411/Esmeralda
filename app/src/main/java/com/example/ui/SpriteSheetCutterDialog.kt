package com.example.ui

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.CropFree
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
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
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class SheetCropMode { GRID, FREE }
private enum class FreeHandle { NONE, MOVE, TL, TR, BL, BR }

/**
 * Allows loading any-size sprite sheet from Gallery or Files (OOM-safe sampled decode),
 * selecting a sprite either via Grid slicing (Rows × Columns) or Free draggable crop box,
 * and either sending the cropped slice into the interactive background cutout dialog or
 * encoding it directly.
 */
@Composable
fun SpriteSheetCutterDialog(
    title: String,
    defaultAutoRemoveBg: Boolean = true,
    maxBase64Length: Int = SpriteCodec.MAX_ASSET_BASE64_LENGTH,
    slotChoices: List<Pair<String, String>> = emptyList(),
    initialSlotId: String = "",
    onDismiss: () -> Unit,
    onResult: (slotId: String, base64: String, width: Int, height: Int) -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedSlotId by remember(initialSlotId) {
        mutableStateOf(initialSlotId.ifBlank { slotChoices.firstOrNull()?.first.orEmpty() })
    }
    var sheetBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    var mode by remember { mutableStateOf(SheetCropMode.GRID) }

    // Grid mode parameters
    var colsText by remember { mutableStateOf("4") }
    var rowsText by remember { mutableStateOf("4") }
    var selCol by remember { mutableIntStateOf(0) }
    var selRow by remember { mutableIntStateOf(0) }
    val cols = (colsText.toIntOrNull() ?: 4).coerceIn(1, 32)
    val rows = (rowsText.toIntOrNull() ?: 4).coerceIn(1, 32)

    // Free crop normalized rectangle (0..1)
    var cropL by remember { mutableFloatStateOf(0.15f) }
    var cropT by remember { mutableFloatStateOf(0.15f) }
    var cropR by remember { mutableFloatStateOf(0.65f) }
    var cropB by remember { mutableFloatStateOf(0.65f) }
    var activeHandle by remember { mutableStateOf(FreeHandle.NONE) }

    var openBgEditor by remember { mutableStateOf(defaultAutoRemoveBg) }
    var bgSession by remember { mutableStateOf<SmartBgSession?>(null) }

    fun loadSheet(uri: android.net.Uri?) {
        if (uri == null) return
        isLoading = true
        scope.launch {
            SpriteCodec.decodeSampledBitmapFromUri(context, uri, maxSide = 2048)
                .onSuccess { bmp ->
                    sheetBitmap = bmp
                    selCol = 0
                    selRow = 0
                    cropL = 0.1f; cropT = 0.1f; cropR = 0.5f; cropB = 0.5f
                }
                .onFailure { err ->
                    onNotify(err.localizedMessage ?: "No se pudo abrir la plancha.")
                }
            isLoading = false
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> loadSheet(uri) }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> loadSheet(uri) }

    val sheetImage = remember(sheetBitmap) { sheetBitmap?.asImageBitmap() }

    val cropRectPx: IntArray? = remember(sheetBitmap, mode, cols, rows, selCol, selRow, cropL, cropT, cropR, cropB) {
        val bmp = sheetBitmap ?: return@remember null
        val bw = bmp.width
        val bh = bmp.height
        if (mode == SheetCropMode.GRID) {
            val c = selCol.coerceIn(0, cols - 1)
            val r = selRow.coerceIn(0, rows - 1)
            val x0 = (c * bw) / cols
            val y0 = (r * bh) / rows
            val x1 = ((c + 1) * bw) / cols
            val y1 = ((r + 1) * bh) / rows
            intArrayOf(x0, y0, (x1 - x0).coerceAtLeast(1), (y1 - y0).coerceAtLeast(1))
        } else {
            val x0 = (cropL * bw).roundToInt().coerceIn(0, bw - 1)
            val y0 = (cropT * bh).roundToInt().coerceIn(0, bh - 1)
            val x1 = (cropR * bw).roundToInt().coerceIn(x0 + 1, bw)
            val y1 = (cropB * bh).roundToInt().coerceIn(y0 + 1, bh)
            intArrayOf(x0, y0, (x1 - x0).coerceAtLeast(1), (y1 - y0).coerceAtLeast(1))
        }
    }

    val croppedPreview = remember(sheetBitmap, cropRectPx) {
        val bmp = sheetBitmap ?: return@remember null
        val r = cropRectPx ?: return@remember null
        try {
            Bitmap.createBitmap(bmp, r[0], r[1], r[2], r[3]).asImageBitmap()
        } catch (_: Exception) {
            null
        }
    }

    bgSession?.let { session ->
        ImageImportDialog(
            title = title,
            session = session,
            defaultAutoRemoveBg = defaultAutoRemoveBg,
            defaultTargetSize = 0,
            maxBase64Length = maxBase64Length,
            onDismiss = { bgSession = null },
            onConfirm = { b64, w, h ->
                bgSession = null
                onResult(selectedSlotId, b64, w, h)
            }
        )
        return
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .heightIn(max = 780.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(14.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.ContentCut, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = sheetBitmap?.let { "Plancha cargada: ${it.width}×${it.height} px" }
                                ?: "Abre cualquier imagen grande y recorta el sprite que necesites",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Optional destination slot picker (used from GraphicsStudioScreen)
                if (slotChoices.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Guardar recorte en:", style = MaterialTheme.typography.labelLarge)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            slotChoices.forEach { (id, label) ->
                                FilterChip(
                                    selected = selectedSlotId == id,
                                    onClick = { selectedSlotId = id },
                                    label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }
                }

                // Source buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.weight(1f).testTag("sheet_pick_gallery")
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Galería")
                    }
                    OutlinedButton(
                        onClick = { filePicker.launch(arrayOf("image/*")) },
                        modifier = Modifier.weight(1f).testTag("sheet_pick_files")
                    ) {
                        Icon(Icons.Rounded.FolderOpen, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Archivos")
                    }
                }

                if (sheetImage == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .border(1.5.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator()
                        } else {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(18.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.GridOn,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(34.dp)
                                )
                                Text(
                                    "Selecciona una imagen o plancha de sprites",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    "Compatible con imágenes grandes de cualquier resolución.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    // Mode toggle
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = mode == SheetCropMode.GRID,
                            onClick = { mode = SheetCropMode.GRID },
                            leadingIcon = { Icon(Icons.Rounded.GridOn, null, Modifier.size(16.dp)) },
                            label = { Text("Cuadrícula") }
                        )
                        FilterChip(
                            selected = mode == SheetCropMode.FREE,
                            onClick = { mode = SheetCropMode.FREE },
                            leadingIcon = { Icon(Icons.Rounded.CropFree, null, Modifier.size(16.dp)) },
                            label = { Text("Recorte libre") }
                        )
                    }

                    if (mode == SheetCropMode.GRID) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = colsText,
                                onValueChange = { colsText = it.filter(Char::isDigit).take(2) },
                                label = { Text("Columnas") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = rowsText,
                                onValueChange = { rowsText = it.filter(Char::isDigit).take(2) },
                                label = { Text("Filas") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "Celda\n${selCol.coerceIn(0, cols - 1) + 1}, ${selRow.coerceIn(0, rows - 1) + 1}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    // Interactive sheet canvas
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(270.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .border(1.5.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                            .background(Color(0xFF1A2220))
                    ) {
                        val primaryColor = MaterialTheme.colorScheme.primary
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(sheetImage, mode, cols, rows) {
                                    detectTapGestures { offset ->
                                        if (mode != SheetCropMode.GRID) return@detectTapGestures
                                        val scale = minOf(
                                            size.width / sheetImage.width.toFloat(),
                                            size.height / sheetImage.height.toFloat()
                                        )
                                        val dw = sheetImage.width * scale
                                        val dh = sheetImage.height * scale
                                        val ox = (size.width - dw) / 2f
                                        val oy = (size.height - dh) / 2f
                                        val u = ((offset.x - ox) / dw).coerceIn(0f, 0.9999f)
                                        val v = ((offset.y - oy) / dh).coerceIn(0f, 0.9999f)
                                        selCol = (u * cols).toInt().coerceIn(0, cols - 1)
                                        selRow = (v * rows).toInt().coerceIn(0, rows - 1)
                                    }
                                }
                                .pointerInput(sheetImage, mode) {
                                    detectDragGestures(
                                        onDragStart = { start ->
                                            if (mode != SheetCropMode.FREE) return@detectDragGestures
                                            val scale = minOf(
                                                size.width / sheetImage.width.toFloat(),
                                                size.height / sheetImage.height.toFloat()
                                            )
                                            val dw = sheetImage.width * scale
                                            val dh = sheetImage.height * scale
                                            val ox = (size.width - dw) / 2f
                                            val oy = (size.height - dh) / 2f
                                            val lx = ox + cropL * dw
                                            val ty = oy + cropT * dh
                                            val rx = ox + cropR * dw
                                            val by = oy + cropB * dh
                                            val hit = 34.dp.toPx()
                                            activeHandle = when {
                                                abs(start.x - lx) < hit && abs(start.y - ty) < hit -> FreeHandle.TL
                                                abs(start.x - rx) < hit && abs(start.y - ty) < hit -> FreeHandle.TR
                                                abs(start.x - lx) < hit && abs(start.y - by) < hit -> FreeHandle.BL
                                                abs(start.x - rx) < hit && abs(start.y - by) < hit -> FreeHandle.BR
                                                start.x in lx..rx && start.y in ty..by -> FreeHandle.MOVE
                                                else -> FreeHandle.NONE
                                            }
                                        },
                                        onDragEnd = { activeHandle = FreeHandle.NONE },
                                        onDragCancel = { activeHandle = FreeHandle.NONE },
                                        onDrag = { change, dragAmount ->
                                            if (mode != SheetCropMode.FREE || activeHandle == FreeHandle.NONE) return@detectDragGestures
                                            change.consume()
                                            val scale = minOf(
                                                size.width / sheetImage.width.toFloat(),
                                                size.height / sheetImage.height.toFloat()
                                            )
                                            val dw = (sheetImage.width * scale).coerceAtLeast(1f)
                                            val dh = (sheetImage.height * scale).coerceAtLeast(1f)
                                            val dx = dragAmount.x / dw
                                            val dy = dragAmount.y / dh
                                            val minSpan = 0.04f
                                            when (activeHandle) {
                                                FreeHandle.TL -> {
                                                    cropL = (cropL + dx).coerceIn(0f, cropR - minSpan)
                                                    cropT = (cropT + dy).coerceIn(0f, cropB - minSpan)
                                                }
                                                FreeHandle.TR -> {
                                                    cropR = (cropR + dx).coerceIn(cropL + minSpan, 1f)
                                                    cropT = (cropT + dy).coerceIn(0f, cropB - minSpan)
                                                }
                                                FreeHandle.BL -> {
                                                    cropL = (cropL + dx).coerceIn(0f, cropR - minSpan)
                                                    cropB = (cropB + dy).coerceIn(cropT + minSpan, 1f)
                                                }
                                                FreeHandle.BR -> {
                                                    cropR = (cropR + dx).coerceIn(cropL + minSpan, 1f)
                                                    cropB = (cropB + dy).coerceIn(cropT + minSpan, 1f)
                                                }
                                                FreeHandle.MOVE -> {
                                                    val w = cropR - cropL
                                                    val h = cropB - cropT
                                                    val nl = (cropL + dx).coerceIn(0f, 1f - w)
                                                    val nt = (cropT + dy).coerceIn(0f, 1f - h)
                                                    cropL = nl; cropR = nl + w
                                                    cropT = nt; cropB = nt + h
                                                }
                                                FreeHandle.NONE -> Unit
                                            }
                                        }
                                    )
                                }
                        ) {
                            // Checkerboard backdrop
                            val cell = 18f
                            val cc = (size.width / cell).toInt() + 1
                            val rr = (size.height / cell).toInt() + 1
                            for (r in 0 until rr) {
                                for (c in 0 until cc) {
                                    drawRect(
                                        if ((r + c) % 2 == 0) Color(0xFF283330) else Color(0xFF394743),
                                        Offset(c * cell, r * cell),
                                        Size(cell + 0.5f, cell + 0.5f)
                                    )
                                }
                            }
                            val scale = minOf(
                                size.width / sheetImage.width.toFloat(),
                                size.height / sheetImage.height.toFloat()
                            )
                            val dw = (sheetImage.width * scale).roundToInt().coerceAtLeast(1)
                            val dh = (sheetImage.height * scale).roundToInt().coerceAtLeast(1)
                            val ox = ((size.width - dw) / 2f).roundToInt()
                            val oy = ((size.height - dh) / 2f).roundToInt()
                            drawImage(
                                image = sheetImage,
                                dstOffset = IntOffset(ox, oy),
                                dstSize = IntSize(dw, dh),
                                filterQuality = if (maxOf(sheetImage.width, sheetImage.height) <= 256) FilterQuality.None else FilterQuality.Low
                            )

                            if (mode == SheetCropMode.GRID) {
                                val cw = dw.toFloat() / cols
                                val ch = dh.toFloat() / rows
                                for (i in 0..cols) {
                                    val x = ox + i * cw
                                    drawLine(Color.White.copy(alpha = 0.45f), Offset(x, oy.toFloat()), Offset(x, oy + dh.toFloat()), 1.2f)
                                }
                                for (j in 0..rows) {
                                    val y = oy + j * ch
                                    drawLine(Color.White.copy(alpha = 0.45f), Offset(ox.toFloat(), y), Offset(ox + dw.toFloat(), y), 1.2f)
                                }
                                val sx = ox + selCol.coerceIn(0, cols - 1) * cw
                                val sy = oy + selRow.coerceIn(0, rows - 1) * ch
                                drawRect(
                                    color = primaryColor.copy(alpha = 0.22f),
                                    topLeft = Offset(sx, sy),
                                    size = Size(cw, ch)
                                )
                                drawRect(
                                    color = Color(0xFFFACC15),
                                    topLeft = Offset(sx, sy),
                                    size = Size(cw, ch),
                                    style = Stroke(width = 3.5f)
                                )
                            } else {
                                val lx = ox + cropL * dw
                                val ty = oy + cropT * dh
                                val rx = ox + cropR * dw
                                val by = oy + cropB * dh
                                drawRect(
                                    color = Color.Black.copy(alpha = 0.42f),
                                    topLeft = Offset(ox.toFloat(), oy.toFloat()),
                                    size = Size(dw.toFloat(), (ty - oy).coerceAtLeast(0f))
                                )
                                drawRect(
                                    color = Color.Black.copy(alpha = 0.42f),
                                    topLeft = Offset(ox.toFloat(), by),
                                    size = Size(dw.toFloat(), (oy + dh - by).coerceAtLeast(0f))
                                )
                                drawRect(
                                    color = Color.Black.copy(alpha = 0.42f),
                                    topLeft = Offset(ox.toFloat(), ty),
                                    size = Size((lx - ox).coerceAtLeast(0f), (by - ty).coerceAtLeast(0f))
                                )
                                drawRect(
                                    color = Color.Black.copy(alpha = 0.42f),
                                    topLeft = Offset(rx, ty),
                                    size = Size((ox + dw - rx).coerceAtLeast(0f), (by - ty).coerceAtLeast(0f))
                                )
                                drawRect(
                                    color = Color(0xFFFACC15),
                                    topLeft = Offset(lx, ty),
                                    size = Size((rx - lx).coerceAtLeast(1f), (by - ty).coerceAtLeast(1f)),
                                    style = Stroke(width = 3.5f)
                                )
                                listOf(Offset(lx, ty), Offset(rx, ty), Offset(lx, by), Offset(rx, by)).forEach { pt ->
                                    drawCircle(Color(0xFFFACC15), radius = 9.dp.toPx(), center = pt)
                                    drawCircle(Color(0xFF14241E), radius = 5.dp.toPx(), center = pt)
                                }
                            }
                        }
                    }

                    // Cropped slice preview + bg removal toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp))
                                .background(Color(0xFF283330)),
                            contentAlignment = Alignment.Center
                        ) {
                            croppedPreview?.let { bmp ->
                                Canvas(Modifier.fillMaxSize().padding(4.dp)) {
                                    val s = minOf(size.width / bmp.width, size.height / bmp.height)
                                    val dw = (bmp.width * s).roundToInt().coerceAtLeast(1)
                                    val dh = (bmp.height * s).roundToInt().coerceAtLeast(1)
                                    drawImage(
                                        image = bmp,
                                        dstOffset = IntOffset(((size.width - dw) / 2f).roundToInt(), ((size.height - dh) / 2f).roundToInt()),
                                        dstSize = IntSize(dw, dh),
                                        filterQuality = FilterQuality.None
                                    )
                                }
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            val r = cropRectPx
                            Text(
                                text = if (r != null) "Recorte: ${r[2]}×${r[3]} px" else "Recorte",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Limpiar fondo después", style = MaterialTheme.typography.bodySmall)
                                Switch(checked = openBgEditor, onCheckedChange = { openBgEditor = it })
                            }
                        }
                    }
                }

                // Footer buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                        Text("Cancelar")
                    }
                    Button(
                        enabled = sheetBitmap != null && cropRectPx != null && !isLoading,
                        onClick = {
                            val bmp = sheetBitmap ?: return@Button
                            val r = cropRectPx ?: return@Button
                            isLoading = true
                            scope.launch {
                                val cropped = withContext(Dispatchers.Default) {
                                    Bitmap.createBitmap(bmp, r[0], r[1], r[2], r[3])
                                }
                                if (openBgEditor) {
                                    val session = SpriteCodec.createBgSessionFromBitmap(cropped, SpriteCodec.MAX_IMPORT_CANVAS)
                                    isLoading = false
                                    bgSession = session
                                } else {
                                    val encoded = withContext(Dispatchers.Default) {
                                        SpriteCodec.encodeBitmapToBase64(cropped, maxBase64Length)
                                    }
                                    isLoading = false
                                    onResult(selectedSlotId, encoded, cropped.width, cropped.height)
                                }
                            }
                        },
                        modifier = Modifier.weight(1f).testTag("sheet_use_crop_button")
                    ) {
                        Text(if (openBgEditor) "Ajustar recorte" else "Usar recorte")
                    }
                }
            }
        }
    }
}

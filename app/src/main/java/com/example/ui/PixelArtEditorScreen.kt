package com.example.ui

import android.graphics.Color as AndroidColor
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.FormatColorFill
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.SpriteCodec
import java.util.ArrayDeque

private enum class PixelTool { BRUSH, ERASER, FILL, PICKER, PAN }

private data class PixelSnapshot(val size: Int, val pixels: IntArray)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PixelArtEditorScreen(
    title: String,
    initialBase64: String?,
    maxBase64Length: Int = SpriteCodec.MAX_ASSET_BASE64_LENGTH,
    onBack: () -> Unit,
    onSaveBase64: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    var gridSize by remember(initialBase64) {
        mutableIntStateOf(SpriteCodec.detectSpriteSize(initialBase64))
    }
    var pixels by remember(initialBase64) {
        mutableStateOf(SpriteCodec.decodeBase64ToPixels(initialBase64, gridSize))
    }
    val undoStack = remember { mutableStateListOf<PixelSnapshot>() }
    var activeTool by remember { mutableStateOf(PixelTool.BRUSH) }
    var selectedColor by remember { mutableStateOf(SpriteCodec.pixelPalette[12]) }
    var mirrorX by remember { mutableStateOf(false) }
    var showGrid by remember { mutableStateOf(true) }
    var showCustomSizeDialog by remember { mutableStateOf(false) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }
    var revision by remember { mutableIntStateOf(0) }

    fun pushUndo() {
        if (undoStack.size >= 20) undoStack.removeAt(0)
        undoStack.add(PixelSnapshot(gridSize, pixels.copyOf()))
    }

    fun resizeCanvas(newSize: Int) {
        if (newSize == gridSize) return
        pushUndo()
        pixels = SpriteCodec.resamplePixels(pixels, gridSize, newSize)
        gridSize = newSize
        zoom = 1f
        panX = 0f
        panY = 0f
        revision++
    }

    fun floodFill(startX: Int, startY: Int, newColor: Int) {
        val currentSize = gridSize
        val target = pixels[startY * currentSize + startX]
        if (target == newColor) return
        val queue = ArrayDeque<Pair<Int, Int>>()
        queue.add(startX to startY)
        while (queue.isNotEmpty()) {
            val (x, y) = queue.removeFirst()
            if (x !in 0 until currentSize || y !in 0 until currentSize) continue
            val idx = y * currentSize + x
            if (pixels[idx] != target) continue
            pixels[idx] = newColor
            queue.add((x + 1) to y)
            queue.add((x - 1) to y)
            queue.add(x to (y + 1))
            queue.add(x to (y - 1))
        }
    }

    fun paintAt(x: Int, y: Int, isTap: Boolean) {
        val currentSize = gridSize
        if (x !in 0 until currentSize || y !in 0 until currentSize) return
        val idx = y * currentSize + x
        when (activeTool) {
            PixelTool.BRUSH -> {
                val argb = SpriteCodec.colorToArgb(selectedColor)
                pixels[idx] = argb
                if (mirrorX) {
                    val mx = (currentSize - 1) - x
                    pixels[y * currentSize + mx] = argb
                }
                revision++
            }
            PixelTool.ERASER -> {
                pixels[idx] = AndroidColor.TRANSPARENT
                if (mirrorX) {
                    val mx = (currentSize - 1) - x
                    pixels[y * currentSize + mx] = AndroidColor.TRANSPARENT
                }
                revision++
            }
            PixelTool.FILL -> if (isTap) {
                floodFill(x, y, SpriteCodec.colorToArgb(selectedColor))
                revision++
            }
            PixelTool.PICKER -> if (isTap) {
                val p = pixels[idx]
                if (AndroidColor.alpha(p) > 0) {
                    selectedColor = Color(p)
                    activeTool = PixelTool.BRUSH
                }
            }
            PixelTool.PAN -> Unit
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Cancelar")
                    }
                },
                title = {
                    Column {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${gridSize}×${gridSize} px · Zoom ${zoom.toInt()}×",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            if (undoStack.isNotEmpty()) {
                                val prev = undoStack.removeAt(undoStack.lastIndex)
                                gridSize = prev.size
                                pixels = prev.pixels
                                revision++
                            }
                        },
                        enabled = undoStack.isNotEmpty()
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Deshacer")
                    }
                    IconButton(onClick = {
                        pushUndo()
                        pixels = IntArray(gridSize * gridSize) { AndroidColor.TRANSPARENT }
                        revision++
                    }) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = "Limpiar lienzo")
                    }
                    Button(
                        onClick = {
                            val b64 = SpriteCodec.encodePixelsToBase64(pixels, gridSize, maxBase64Length)
                            onSaveBase64(b64)
                        },
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .testTag("save_sprite_button")
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Usar")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Canvas resolution selector + Zoom controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SpriteCodec.EDITOR_SIZES.forEach { sizeOption ->
                    FilterChip(
                        selected = gridSize == sizeOption,
                        onClick = { resizeCanvas(sizeOption) },
                        label = {
                            Text(
                                text = "${sizeOption}×${sizeOption}",
                                fontWeight = if (gridSize == sizeOption) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        modifier = Modifier.testTag("pixel_size_$sizeOption")
                    )
                }
                FilterChip(
                    selected = gridSize !in SpriteCodec.EDITOR_SIZES,
                    onClick = { showCustomSizeDialog = true },
                    label = {
                        Text(
                            if (gridSize !in SpriteCodec.EDITOR_SIZES) "${gridSize}×${gridSize}" else "Otro"
                        )
                    },
                    modifier = Modifier.testTag("pixel_size_custom")
                )
                Spacer(Modifier.width(4.dp))
                IconButton(
                    onClick = {
                        zoom = (zoom - 1f).coerceAtLeast(1f)
                        if (zoom == 1f) {
                            panX = 0f
                            panY = 0f
                            if (activeTool == PixelTool.PAN) activeTool = PixelTool.BRUSH
                        }
                    },
                    enabled = zoom > 1f
                ) {
                    Icon(Icons.Rounded.ZoomOut, contentDescription = "Alejar")
                }
                IconButton(
                    onClick = { zoom = (zoom + 1f).coerceAtMost(12f) },
                    enabled = zoom < 12f
                ) {
                    Icon(Icons.Rounded.ZoomIn, contentDescription = "Acercar")
                }
            }

            // Drawing Tool strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = activeTool == PixelTool.BRUSH,
                    onClick = { activeTool = PixelTool.BRUSH },
                    leadingIcon = { Icon(Icons.Rounded.Brush, null, Modifier.size(16.dp)) },
                    label = { Text("Lápiz") }
                )
                FilterChip(
                    selected = activeTool == PixelTool.FILL,
                    onClick = { activeTool = PixelTool.FILL },
                    leadingIcon = { Icon(Icons.Rounded.FormatColorFill, null, Modifier.size(16.dp)) },
                    label = { Text("Relleno") }
                )
                FilterChip(
                    selected = activeTool == PixelTool.ERASER,
                    onClick = { activeTool = PixelTool.ERASER },
                    leadingIcon = { Icon(Icons.Rounded.AutoFixHigh, null, Modifier.size(16.dp)) },
                    label = { Text("Goma") }
                )
                FilterChip(
                    selected = activeTool == PixelTool.PICKER,
                    onClick = { activeTool = PixelTool.PICKER },
                    leadingIcon = { Icon(Icons.Rounded.Colorize, null, Modifier.size(16.dp)) },
                    label = { Text("Gotero") }
                )
                if (zoom > 1f) {
                    FilterChip(
                        selected = activeTool == PixelTool.PAN,
                        onClick = { activeTool = PixelTool.PAN },
                        leadingIcon = { Icon(Icons.Rounded.OpenWith, null, Modifier.size(16.dp)) },
                        label = { Text("Mover") }
                    )
                }
                FilterChip(
                    selected = mirrorX,
                    onClick = { mirrorX = !mirrorX },
                    leadingIcon = { Icon(Icons.Rounded.Flip, null, Modifier.size(16.dp)) },
                    label = { Text("Espejo") }
                )
                FilterChip(
                    selected = showGrid,
                    onClick = { showGrid = !showGrid },
                    leadingIcon = { Icon(Icons.Rounded.GridOn, null, Modifier.size(16.dp)) },
                    label = { Text("Rejilla") }
                )
            }

            // Zoomable Pixel Art Canvas (up to 64x64)
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .clipToBounds()
                    .border(2.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                    .background(Color(0xFF141C18)),
                contentAlignment = Alignment.Center
            ) {
                val side = minOf(maxWidth, maxHeight)
                Canvas(
                    modifier = Modifier
                        .size(side)
                        .graphicsLayer {
                            scaleX = zoom
                            scaleY = zoom
                            val maxShift = (size.width * (zoom - 1f)) / 2f
                            translationX = panX.coerceIn(-maxShift, maxShift)
                            translationY = panY.coerceIn(-maxShift, maxShift)
                        }
                        .pointerInput(activeTool, selectedColor, mirrorX, gridSize, zoom) {
                            detectTapGestures { offset ->
                                if (activeTool == PixelTool.PAN) return@detectTapGestures
                                if (activeTool != PixelTool.PICKER) pushUndo()
                                val x = (offset.x / (size.width / gridSize.toFloat())).toInt()
                                val y = (offset.y / (size.height / gridSize.toFloat())).toInt()
                                paintAt(x, y, isTap = true)
                            }
                        }
                        .pointerInput(activeTool, selectedColor, mirrorX, gridSize, zoom) {
                            detectDragGestures(
                                onDragStart = {
                                    if (activeTool == PixelTool.BRUSH || activeTool == PixelTool.ERASER) pushUndo()
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    if (activeTool == PixelTool.PAN) {
                                        val maxShift = (size.width * (zoom - 1f)) / 2f
                                        panX = (panX + dragAmount.x * zoom).coerceIn(-maxShift, maxShift)
                                        panY = (panY + dragAmount.y * zoom).coerceIn(-maxShift, maxShift)
                                    } else {
                                        val x = (change.position.x / (size.width / gridSize.toFloat())).toInt()
                                        val y = (change.position.y / (size.height / gridSize.toFloat())).toInt()
                                        paintAt(x, y, isTap = false)
                                    }
                                }
                            )
                        }
                ) {
                    @Suppress("UNUSED_EXPRESSION")
                    revision
                    val currentSize = gridSize
                    val cell = size.width / currentSize
                    // Lightweight checkerboard background (capped at 32 cells) so 96x96–256x256 canvases stay 60fps
                    val bgCount = minOf(currentSize, 32)
                    val bgCell = size.width / bgCount
                    for (by in 0 until bgCount) {
                        for (bx in 0 until bgCount) {
                            val checker = if ((bx + by) % 2 == 0) Color(0xFF1F2A25) else Color(0xFF283730)
                            drawRect(checker, Offset(bx * bgCell, by * bgCell), Size(bgCell + 0.5f, bgCell + 0.5f))
                        }
                    }
                    for (y in 0 until currentSize) {
                        val rowOff = y * currentSize
                        for (x in 0 until currentSize) {
                            val argb = pixels[rowOff + x]
                            if (AndroidColor.alpha(argb) > 0) {
                                drawRect(Color(argb), Offset(x * cell, y * cell), Size(cell + 0.5f, cell + 0.5f))
                            }
                        }
                    }
                    // Hide ultra-dense gridlines until zoomed in enough so colors remain crisp
                    if (showGrid && cell * zoom >= 6f) {
                        val gridColor = Color.White.copy(alpha = if (currentSize >= 64) 0.08f else 0.12f)
                        for (i in 1 until currentSize) {
                            drawLine(gridColor, Offset(i * cell, 0f), Offset(i * cell, size.height), strokeWidth = 1f / zoom)
                            drawLine(gridColor, Offset(0f, i * cell), Offset(size.width, i * cell), strokeWidth = 1f / zoom)
                        }
                    }
                    if (mirrorX) {
                        val mid = size.width / 2f
                        drawLine(Color(0xFF10B981).copy(alpha = 0.6f), Offset(mid, 0f), Offset(mid, size.height), strokeWidth = 2f)
                    }
                }
            }

            // Live mini preview + 36-color Palette
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Canvas(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
                    ) {
                        @Suppress("UNUSED_EXPRESSION")
                        revision
                        val currentSize = gridSize
                        val c = size.width / currentSize
                        for (y in 0 until currentSize) {
                            for (x in 0 until currentSize) {
                                val argb = pixels[y * currentSize + x]
                                if (AndroidColor.alpha(argb) > 0) {
                                    drawRect(Color(argb), Offset(x * c, y * c), Size(c + 0.5f, c + 0.5f))
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SpriteCodec.pixelPalette.forEach { color ->
                            val isSelected = selectedColor == color && activeTool == PixelTool.BRUSH
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(color)
                                    .border(
                                        width = if (isSelected) 3.dp else 1.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.25f),
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        selectedColor = color
                                        activeTool = PixelTool.BRUSH
                                    }
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(2.dp))
        }
    }

    if (showCustomSizeDialog) {
        var sizeInput by remember { mutableStateOf(gridSize.toString()) }
        val parsed = sizeInput.toIntOrNull()?.coerceIn(
            SpriteCodec.MIN_CUSTOM_EDITOR_SIZE,
            SpriteCodec.MAX_CUSTOM_EDITOR_SIZE
        ) ?: gridSize
        AlertDialog(
            onDismissRequest = { showCustomSizeDialog = false },
            title = { Text("Tamaño de lienzo personalizado") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Elige cualquier resolución entre ${SpriteCodec.MIN_CUSTOM_EDITOR_SIZE}×${SpriteCodec.MIN_CUSTOM_EDITOR_SIZE} y ${SpriteCodec.MAX_CUSTOM_EDITOR_SIZE}×${SpriteCodec.MAX_CUSTOM_EDITOR_SIZE} px (para imágenes importadas puedes usar hasta Original / 512 px).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = sizeInput,
                        onValueChange = { sizeInput = it.filter(Char::isDigit).take(3) },
                        label = { Text("Píxeles por lado") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    resizeCanvas(parsed)
                    showCustomSizeDialog = false
                }) {
                    Text("Aplicar (${parsed}×${parsed})")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomSizeDialog = false }) { Text("Cancelar") }
            }
        )
    }
}

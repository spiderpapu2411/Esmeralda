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
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.SpriteCodec
import java.util.ArrayDeque

private enum class PixelTool { BRUSH, ERASER, FILL, PICKER }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PixelArtEditorScreen(
    title: String,
    initialBase64: String?,
    onBack: () -> Unit,
    onSaveBase64: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    val gridSize = SpriteCodec.EDITOR_SIZE
    val pixels = remember(initialBase64) {
        mutableStateListOf<Int>().apply {
            addAll(SpriteCodec.decodeBase64ToPixels(initialBase64, gridSize).toList())
        }
    }
    val undoStack = remember { mutableStateListOf<List<Int>>() }
    var activeTool by remember { mutableStateOf(PixelTool.BRUSH) }
    var selectedColor by remember { mutableStateOf(SpriteCodec.pixelPalette[6]) }
    var mirrorX by remember { mutableStateOf(true) }
    var showGrid by remember { mutableStateOf(true) }
    var revision by remember { mutableIntStateOf(0) }

    fun pushUndo() {
        if (undoStack.size >= 20) undoStack.removeAt(0)
        undoStack.add(pixels.toList())
    }

    fun floodFill(startX: Int, startY: Int, newColor: Int) {
        val target = pixels[startY * gridSize + startX]
        if (target == newColor) return
        val queue = ArrayDeque<Pair<Int, Int>>()
        queue.add(startX to startY)
        while (queue.isNotEmpty()) {
            val (x, y) = queue.removeFirst()
            if (x !in 0 until gridSize || y !in 0 until gridSize) continue
            val idx = y * gridSize + x
            if (pixels[idx] != target) continue
            pixels[idx] = newColor
            queue.add((x + 1) to y)
            queue.add((x - 1) to y)
            queue.add(x to (y + 1))
            queue.add(x to (y - 1))
        }
    }

    fun paintAt(x: Int, y: Int, isTap: Boolean) {
        if (x !in 0 until gridSize || y !in 0 until gridSize) return
        val idx = y * gridSize + x
        when (activeTool) {
            PixelTool.BRUSH -> {
                val argb = SpriteCodec.colorToArgb(selectedColor)
                pixels[idx] = argb
                if (mirrorX) {
                    val mx = (gridSize - 1) - x
                    pixels[y * gridSize + mx] = argb
                }
                revision++
            }
            PixelTool.ERASER -> {
                pixels[idx] = AndroidColor.TRANSPARENT
                if (mirrorX) {
                    val mx = (gridSize - 1) - x
                    pixels[y * gridSize + mx] = AndroidColor.TRANSPARENT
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
                title = { Text(title, style = MaterialTheme.typography.titleMedium) },
                actions = {
                    IconButton(
                        onClick = {
                            if (undoStack.isNotEmpty()) {
                                val prev = undoStack.removeAt(undoStack.lastIndex)
                                pixels.clear()
                                pixels.addAll(prev)
                                revision++
                            }
                        },
                        enabled = undoStack.isNotEmpty()
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Deshacer")
                    }
                    IconButton(onClick = {
                        pushUndo()
                        for (i in pixels.indices) pixels[i] = AndroidColor.TRANSPARENT
                        revision++
                    }) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = "Limpiar lienzo")
                    }
                    Button(
                        onClick = {
                            val b64 = SpriteCodec.encodePixelsToBase64(pixels.toIntArray(), gridSize)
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
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Tool strip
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

            // 24x24 Canvas
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                val side = minOf(maxWidth, maxHeight)
                Canvas(
                    modifier = Modifier
                        .size(side)
                        .clip(RoundedCornerShape(12.dp))
                        .border(2.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                        .pointerInput(activeTool, selectedColor, mirrorX) {
                            detectTapGestures { offset ->
                                if (activeTool != PixelTool.PICKER) pushUndo()
                                val x = (offset.x / (size.width / gridSize.toFloat())).toInt()
                                val y = (offset.y / (size.height / gridSize.toFloat())).toInt()
                                paintAt(x, y, isTap = true)
                            }
                        }
                        .pointerInput(activeTool, selectedColor, mirrorX) {
                            detectDragGestures(
                                onDragStart = {
                                    if (activeTool == PixelTool.BRUSH || activeTool == PixelTool.ERASER) pushUndo()
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    val x = (change.position.x / (size.width / gridSize.toFloat())).toInt()
                                    val y = (change.position.y / (size.height / gridSize.toFloat())).toInt()
                                    paintAt(x, y, isTap = false)
                                }
                            )
                        }
                ) {
                    // Observe revision for snappy redraws
                    @Suppress("UNUSED_EXPRESSION")
                    revision
                    val cell = size.width / gridSize
                    for (y in 0 until gridSize) {
                        for (x in 0 until gridSize) {
                            val checker = if ((x + y) % 2 == 0) Color(0xFF1F2A25) else Color(0xFF283730)
                            drawRect(checker, Offset(x * cell, y * cell), Size(cell + 0.5f, cell + 0.5f))
                            val argb = pixels[y * gridSize + x]
                            if (AndroidColor.alpha(argb) > 0) {
                                drawRect(Color(argb), Offset(x * cell, y * cell), Size(cell + 0.5f, cell + 0.5f))
                            }
                        }
                    }
                    if (showGrid) {
                        val gridColor = Color.White.copy(alpha = 0.08f)
                        for (i in 1 until gridSize) {
                            drawLine(gridColor, Offset(i * cell, 0f), Offset(i * cell, size.height), strokeWidth = 1f)
                            drawLine(gridColor, Offset(0f, i * cell), Offset(size.width, i * cell), strokeWidth = 1f)
                        }
                    }
                    if (mirrorX) {
                        val mid = size.width / 2f
                        drawLine(Color(0xFF10B981).copy(alpha = 0.5f), Offset(mid, 0f), Offset(mid, size.height), strokeWidth = 2f)
                    }
                }
            }

            // Live mini preview + Palette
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
                    // Crisp live preview
                    Canvas(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        @Suppress("UNUSED_EXPRESSION")
                        revision
                        val c = size.width / gridSize
                        for (y in 0 until gridSize) {
                            for (x in 0 until gridSize) {
                                val argb = pixels[y * gridSize + x]
                                if (AndroidColor.alpha(argb) > 0) {
                                    drawRect(Color(argb), Offset(x * c, y * c), Size(c + 0.5f, c + 0.5f))
                                }
                            }
                        }
                    }

                    // 24-color palette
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
            Spacer(Modifier.height(4.dp))
        }
    }
}

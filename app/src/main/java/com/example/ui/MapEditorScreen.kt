package com.example.ui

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoorFront
import androidx.compose.material.icons.rounded.Grass
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Signpost
import androidx.compose.material.icons.rounded.SportsMma
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.engine.drawCharacterSprite
import com.example.engine.drawPixelTileById
import com.example.engine.drawSignpost
import com.example.model.Creature
import com.example.model.EncounterRule
import com.example.model.Facing
import com.example.model.GameMap
import com.example.model.MapTheme
import com.example.model.Portal
import com.example.model.Signpost
import com.example.model.SpriteAssetSlots
import com.example.model.SpriteCodec
import com.example.model.TileType
import com.example.model.Trainer
import com.example.model.parseHexColor

private enum class MapTool { PAINT, PORTAL, SIGNPOST }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapEditorScreen(
    initialMap: GameMap,
    allMaps: List<GameMap>,
    creatures: List<Creature>,
    trainersOnMap: List<Trainer>,
    customAssets: Map<String, String> = emptyMap(),
    customTileLabels: Map<Int, String> = emptyMap(),
    onBack: () -> Unit,
    onOpenBattleStage: (GameMap) -> Unit = {},
    onSave: (GameMap) -> Unit
) {
    BackHandler(onBack = onBack)

    var name by remember(initialMap.id) { mutableStateOf(initialMap.name) }
    var groupName by remember(initialMap.id) { mutableStateOf(initialMap.groupName.orEmpty()) }
    var encounterRatePercent by remember(initialMap.id) { mutableIntStateOf(initialMap.encounterRatePercent.coerceIn(0, 100)) }
    var theme by remember(initialMap.id) { mutableStateOf(MapTheme.fromKey(initialMap.theme)) }
    var customThemeName by remember(initialMap.id) { mutableStateOf(initialMap.customThemeName.orEmpty()) }
    var customGroundHex by remember(initialMap.id) { mutableStateOf(initialMap.customGroundHex ?: "#6D28D9") }
    var width by remember(initialMap.id) { mutableIntStateOf(initialMap.width) }
    var height by remember(initialMap.id) { mutableIntStateOf(initialMap.height) }

    val customGroundColor = if (theme == MapTheme.CUSTOM) parseHexColor(customGroundHex, Color(0xFF6D28D9)) else null
    val existingGroups = remember(allMaps) {
        allMaps.mapNotNull { it.groupName?.trim()?.takeIf(String::isNotEmpty) }.distinct().sorted()
    }

    val tiles = remember(initialMap.id) {
        mutableStateListOf<Int>().apply { addAll(initialMap.tileArray().toList()) }
    }
    val undoStack = remember { mutableStateListOf<Triple<Int, Int, List<Int>>>() }
    val portals = remember(initialMap.id) {
        mutableStateListOf<Portal>().apply { addAll(initialMap.portals) }
    }
    val signposts = remember(initialMap.id) {
        mutableStateListOf<Signpost>().apply { addAll(initialMap.signposts) }
    }
    val encounters = remember(initialMap.id) {
        mutableStateListOf<EncounterRule>().apply { addAll(initialMap.encounters) }
    }

    var selectedTileId by remember { mutableIntStateOf(TileType.GRASS.id) }
    var tool by remember { mutableStateOf(MapTool.PAINT) }
    var showEncountersDialog by remember { mutableStateOf(false) }
    var showResizeDialog by remember { mutableStateOf(false) }
    var showCustomBiomeDialog by remember { mutableStateOf(false) }
    var portalTargetCoord by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var signpostTargetCoord by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    val customBitmaps = remember(customAssets) {
        customAssets.mapValues { (_, b64) -> SpriteCodec.decodeBase64ToImageBitmap(b64) }
    }

    fun buildCurrentMap(): GameMap {
        val validHex = if (Regex("^#[0-9A-Fa-f]{6}$").matches(customGroundHex)) customGroundHex.uppercase() else "#6D28D9"
        return initialMap.copy(
            name = name.ifBlank { "Mapa" },
            width = width,
            height = height,
            theme = theme.key,
            customThemeName = if (theme == MapTheme.CUSTOM) customThemeName.trim().ifBlank { "Mi Bioma" } else null,
            customGroundHex = if (theme == MapTheme.CUSTOM) validHex else null,
            groupName = groupName.trim().take(40).ifBlank { null },
            encounterRatePercent = encounterRatePercent.coerceIn(0, 100),
            tilesCsv = GameMap.encodeTiles(tiles.toIntArray()),
            portals = portals.toList(),
            signposts = signposts.toList(),
            encounters = encounters.toList()
        )
    }

    fun pushUndo() {
        if (undoStack.size >= 16) undoStack.removeAt(0)
        undoStack.add(Triple(width, height, tiles.toList()))
    }

    fun applyAt(x: Int, y: Int) {
        if (x !in 0 until width || y !in 0 until height) return
        when (tool) {
            MapTool.PAINT -> {
                val idx = y * width + x
                if (tiles[idx] != selectedTileId) {
                    tiles[idx] = selectedTileId
                }
            }
            MapTool.PORTAL -> {
                portalTargetCoord = x to y
            }
            MapTool.SIGNPOST -> {
                signpostTargetCoord = x to y
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Volver")
                    }
                },
                title = {
                    Text(
                        text = name.ifBlank { "Editor de Mapa" },
                        style = MaterialTheme.typography.titleMedium
                    )
                },
                actions = {
                    IconButton(
                        onClick = {
                            if (undoStack.isNotEmpty()) {
                                val (pw, ph, prev) = undoStack.removeAt(undoStack.lastIndex)
                                width = pw
                                height = ph
                                tiles.clear()
                                tiles.addAll(prev)
                            }
                        },
                        enabled = undoStack.isNotEmpty()
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Deshacer")
                    }
                    IconButton(onClick = { showEncountersDialog = true }) {
                        Icon(Icons.Rounded.Grass, contentDescription = "Encuentros salvajes")
                    }
                    Button(
                        onClick = { onSave(buildCurrentMap()) },
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .testTag("save_map_button")
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Guardar")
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
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Name + group row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(50) },
                    label = { Text("Nombre") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = groupName,
                    onValueChange = { groupName = it.take(40) },
                    label = { Text("Grupo / Zona") },
                    placeholder = { Text("Ej: Rutas") },
                    singleLine = true,
                    modifier = Modifier.weight(0.9f)
                )
            }
            if (existingGroups.isNotEmpty()) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    existingGroups.forEach { grp ->
                        FilterChip(
                            selected = groupName.equals(grp, ignoreCase = true),
                            onClick = { groupName = grp },
                            label = { Text(grp, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = tool == MapTool.PAINT,
                    onClick = { tool = MapTool.PAINT },
                    leadingIcon = { Icon(Icons.Rounded.Brush, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Pintar") }
                )
                FilterChip(
                    selected = tool == MapTool.PORTAL,
                    onClick = { tool = MapTool.PORTAL },
                    leadingIcon = { Icon(Icons.Rounded.DoorFront, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Portal (${portals.size})") }
                )
                FilterChip(
                    selected = tool == MapTool.SIGNPOST,
                    onClick = { tool = MapTool.SIGNPOST },
                    leadingIcon = { Icon(Icons.Rounded.Signpost, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Cartel (${signposts.size})") }
                )
                FilterChip(
                    selected = false,
                    onClick = { onOpenBattleStage(buildCurrentMap()) },
                    leadingIcon = { Icon(Icons.Rounded.SportsMma, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Arena de pelea") }
                )
                FilterChip(
                    selected = false,
                    onClick = { showResizeDialog = true },
                    leadingIcon = { Icon(Icons.Rounded.AspectRatio, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("${width}×${height}") }
                )
                if (theme == MapTheme.CUSTOM) {
                    FilterChip(
                        selected = true,
                        onClick = { showCustomBiomeDialog = true },
                        leadingIcon = { Icon(Icons.Rounded.Palette, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(customThemeName.ifBlank { "Mi Bioma" }) }
                    )
                }
                MapTheme.entries.forEach { option ->
                    val dotColor = if (option == MapTheme.CUSTOM) parseHexColor(customGroundHex) else parseHexColor(option.previewHex)
                    FilterChip(
                        selected = theme == option,
                        onClick = {
                            theme = option
                            if (option == MapTheme.CUSTOM) showCustomBiomeDialog = true
                        },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(dotColor)
                                    .border(0.8.dp, Color.Black.copy(alpha = 0.25f), CircleShape)
                            )
                        },
                        label = { Text(option.label) }
                    )
                }
            }

            // Interactive pixel grid canvas
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val cellW = maxWidth / width
                    val cellH = maxHeight / height
                    val cellDp = minOf(cellW, cellH)
                    val canvasW = cellDp * width
                    val canvasH = cellDp * height

                    Canvas(
                        modifier = Modifier
                            .size(width = canvasW, height = canvasH)
                            .clip(RoundedCornerShape(8.dp))
                            .border(1.5.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
                            .pointerInput(tool, selectedTileId, width, height) {
                                detectTapGestures { offset ->
                                    if (tool == MapTool.PAINT) pushUndo()
                                    val tx = (offset.x / (size.width / width.toFloat())).toInt()
                                    val ty = (offset.y / (size.height / height.toFloat())).toInt()
                                    applyAt(tx, ty)
                                }
                            }
                            .pointerInput(tool, selectedTileId, width, height) {
                                detectDragGestures(
                                    onDragStart = {
                                        if (tool == MapTool.PAINT) pushUndo()
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        if (tool == MapTool.PAINT) {
                                            val tx = (change.position.x / (size.width / width.toFloat())).toInt()
                                            val ty = (change.position.y / (size.height / height.toFloat())).toInt()
                                            applyAt(tx, ty)
                                        }
                                    }
                                )
                            }
                    ) {
                        val tilePx = size.width / width
                        val portalSet = portals.map { it.fromX to it.fromY }.toSet()
                        for (y in 0 until height) {
                            for (x in 0 until width) {
                                val rawId = tiles[y * width + x]
                                drawPixelTileById(
                                    tileId = rawId,
                                    theme = theme,
                                    left = x * tilePx,
                                    top = y * tilePx,
                                    tileSize = tilePx,
                                    isPortal = portalSet.contains(x to y),
                                    customBitmaps = customBitmaps,
                                    customGroundColor = customGroundColor
                                )
                            }
                        }
                        // Crisp faint grid overlay
                        val gridColor = Color.Black.copy(alpha = 0.14f)
                        for (x in 0..width) {
                            drawLine(gridColor, Offset(x * tilePx, 0f), Offset(x * tilePx, size.height), strokeWidth = 1f)
                        }
                        for (y in 0..height) {
                            drawLine(gridColor, Offset(0f, y * tilePx), Offset(size.width, y * tilePx), strokeWidth = 1f)
                        }
                        // Render signposts on this map
                        signposts.forEach { sp ->
                            if (sp.x in 0 until width && sp.y in 0 until height) {
                                drawSignpost(sp.x * tilePx, sp.y * tilePx, tilePx)
                            }
                        }
                        // Render NPCs on this map
                        trainersOnMap.forEach { tr ->
                            if (tr.posX in 0 until width && tr.posY in 0 until height) {
                                drawCharacterSprite(
                                    left = tr.posX * tilePx,
                                    top = tr.posY * tilePx,
                                    tileSize = tilePx,
                                    facing = Facing.fromKey(tr.facing),
                                    styleId = tr.spriteStyle,
                                    customBitmap = customBitmaps[SpriteAssetSlots.npcAssetId(tr.spriteStyle)]
                                )
                            }
                        }
                    }
                }
            }

            // Tile palette bar
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val paletteItems: List<Pair<Int, String>> = buildList {
                        TileType.entries.forEach { add(it.id to it.label) }
                        for (idx in 0 until TileType.CUSTOM_TILE_COUNT) {
                            val tid = TileType.customTileIdForIndex(idx)
                            add(tid to (customTileLabels[tid] ?: "Obj ${idx + 1}"))
                        }
                    }
                    paletteItems.forEach { (tileId, tileLabel) ->
                        val active = tool == MapTool.PAINT && selectedTileId == tileId
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .border(
                                    width = if (active) 2.5.dp else 1.dp,
                                    color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable {
                                    tool = MapTool.PAINT
                                    selectedTileId = tileId
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Canvas(modifier = Modifier.size(32.dp)) {
                                drawPixelTileById(
                                    tileId = tileId,
                                    theme = theme,
                                    left = 0f,
                                    top = 0f,
                                    tileSize = size.width,
                                    customBitmaps = customBitmaps,
                                    customGroundColor = customGroundColor
                                )
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(tileLabel.take(10), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }

    // Portal editor dialog
    portalTargetCoord?.let { (px, py) ->
        val existing = portals.firstOrNull { it.fromX == px && it.fromY == py }
        val otherMaps = allMaps.filter { it.id != initialMap.id }.ifEmpty { allMaps }
        var destMapId by remember { mutableStateOf(existing?.targetMapId ?: otherMaps.firstOrNull()?.id.orEmpty()) }
        var destX by remember { mutableIntStateOf(existing?.targetX ?: 7) }
        var destY by remember { mutableIntStateOf(existing?.targetY ?: 6) }

        AlertDialog(
            onDismissRequest = { portalTargetCoord = null },
            title = { Text("Portal en ($px, $py)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Mapa destino:", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        otherMaps.forEach { m ->
                            FilterChip(
                                selected = destMapId == m.id,
                                onClick = { destMapId = m.id },
                                label = { Text(m.name) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("X destino", style = MaterialTheme.typography.labelSmall)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = { destX = (destX - 1).coerceAtLeast(0) }) { Text("-") }
                                Text("$destX")
                                TextButton(onClick = { destX = (destX + 1).coerceAtMost(GameMap.MAX_SIZE - 1) }) { Text("+") }
                            }
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Y destino", style = MaterialTheme.typography.labelSmall)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = { destY = (destY - 1).coerceAtLeast(0) }) { Text("-") }
                                Text("$destY")
                                TextButton(onClick = { destY = (destY + 1).coerceAtMost(GameMap.MAX_SIZE - 1) }) { Text("+") }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    portals.removeAll { it.fromX == px && it.fromY == py }
                    if (destMapId.isNotBlank()) {
                        portals.add(Portal(px, py, destMapId, destX, destY))
                    }
                    portalTargetCoord = null
                }) { Text("Guardar portal") }
            },
            dismissButton = {
                Row {
                    if (existing != null) {
                        TextButton(onClick = {
                            portals.removeAll { it.fromX == px && it.fromY == py }
                            portalTargetCoord = null
                        }) { Text("Quitar") }
                    }
                    TextButton(onClick = { portalTargetCoord = null }) { Text("Cancelar") }
                }
            }
        )
    }

    // Signpost editor dialog
    signpostTargetCoord?.let { (sx, sy) ->
        val existing = signposts.firstOrNull { it.x == sx && it.y == sy }
        var text by remember(sx, sy) { mutableStateOf(existing?.text.orEmpty()) }
        AlertDialog(
            onDismissRequest = { signpostTargetCoord = null },
            title = { Text("Cartel en ($sx, $sy)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Este mensaje aparecerá cuando el jugador se acerque al cartel y pulse el botón A.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it.take(240) },
                        label = { Text("Mensaje del cartel") },
                        placeholder = { Text("Ej: ¡Bienvenido a Pueblo Esmeralda!") },
                        minLines = 3,
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    signposts.removeAll { it.x == sx && it.y == sy }
                    if (text.isNotBlank()) {
                        signposts.add(Signpost(sx, sy, text.trim()))
                    }
                    signpostTargetCoord = null
                }) { Text("Guardar cartel") }
            },
            dismissButton = {
                Row {
                    if (existing != null) {
                        TextButton(onClick = {
                            signposts.removeAll { it.x == sx && it.y == sy }
                            signpostTargetCoord = null
                        }) { Text("Quitar", color = MaterialTheme.colorScheme.error) }
                    }
                    TextButton(onClick = { signpostTargetCoord = null }) { Text("Cancelar") }
                }
            }
        )
    }

    // Wild encounters dialog with % per step, % per creature, and separate % Shiny
    if (showEncountersDialog) {
        var rateText by remember(encounterRatePercent) { mutableStateOf(encounterRatePercent.toString()) }
        AlertDialog(
            onDismissRequest = { showEncountersDialog = false },
            title = { Text("Encuentros en hierba alta") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = rateText,
                        onValueChange = { raw ->
                            val clean = raw.filter(Char::isDigit).take(3)
                            rateText = clean
                            clean.toIntOrNull()?.let { encounterRatePercent = it.coerceIn(0, 100) }
                        },
                        label = { Text("Probabilidad por paso en hierba (%)") },
                        supportingText = { Text("0% nunca · 100% siempre") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (creatures.isEmpty()) {
                        Text("Primero crea criaturas en la pestaña Criaturas.")
                    } else {
                        encounters.forEachIndexed { idx, rule ->
                            val crName = creatures.firstOrNull { it.id == rule.creatureId }?.name ?: "Criatura"
                            var chanceText by remember(idx, rule.creatureId) {
                                mutableStateOf(formatPct(rule.effectivePercent()))
                            }
                            var shinyText by remember(idx, rule.creatureId) {
                                mutableStateOf(formatPct(rule.shinyChancePercent))
                            }
                            var minLvlText by remember(idx, rule.creatureId) { mutableStateOf(rule.minLevel.toString()) }
                            var maxLvlText by remember(idx, rule.creatureId) { mutableStateOf(rule.maxLevel.toString()) }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(crName, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                        TextButton(onClick = {
                                            val ci = creatures.indexOfFirst { it.id == rule.creatureId }
                                            val next = creatures[(ci + 1) % creatures.size]
                                            encounters[idx] = rule.copy(creatureId = next.id)
                                        }) { Text("Cambiar") }
                                        IconButton(onClick = { encounters.removeAt(idx) }) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Quitar")
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        OutlinedTextField(
                                            value = chanceText,
                                            onValueChange = { raw ->
                                                val clean = raw.filter { it.isDigit() || it == '.' }.take(5)
                                                chanceText = clean
                                                clean.toDoubleOrNull()?.let { v ->
                                                    val p = v.coerceIn(0.0, 100.0)
                                                    encounters[idx] = encounters[idx].copy(chancePercent = p, weight = p.toInt().coerceIn(1, 100))
                                                }
                                            },
                                            label = { Text("% Salida") },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            modifier = Modifier.weight(1f)
                                        )
                                        OutlinedTextField(
                                            value = shinyText,
                                            onValueChange = { raw ->
                                                val clean = raw.filter { it.isDigit() || it == '.' }.take(5)
                                                shinyText = clean
                                                clean.toDoubleOrNull()?.let { v ->
                                                    encounters[idx] = encounters[idx].copy(shinyChancePercent = v.coerceIn(0.0, 100.0))
                                                }
                                            },
                                            label = { Text("% Shiny ✨") },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        listOf(0.5, 1.0, 5.0, 10.0, 25.0, 100.0).forEach { pct ->
                                            FilterChip(
                                                selected = rule.shinyChancePercent == pct,
                                                onClick = {
                                                    shinyText = formatPct(pct)
                                                    encounters[idx] = encounters[idx].copy(shinyChancePercent = pct)
                                                },
                                                label = { Text("✨${formatPct(pct)}%", style = MaterialTheme.typography.labelSmall) }
                                            )
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        OutlinedTextField(
                                            value = minLvlText,
                                            onValueChange = { raw ->
                                                val clean = raw.filter(Char::isDigit).take(2)
                                                minLvlText = clean
                                                clean.toIntOrNull()?.let { v ->
                                                    val mn = v.coerceIn(1, 100)
                                                    encounters[idx] = encounters[idx].copy(minLevel = mn, maxLevel = maxOf(mn, encounters[idx].maxLevel))
                                                }
                                            },
                                            label = { Text("Nv. mín") },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            modifier = Modifier.weight(1f)
                                        )
                                        OutlinedTextField(
                                            value = maxLvlText,
                                            onValueChange = { raw ->
                                                val clean = raw.filter(Char::isDigit).take(2)
                                                maxLvlText = clean
                                                clean.toIntOrNull()?.let { v ->
                                                    val mx = v.coerceIn(1, 100)
                                                    encounters[idx] = encounters[idx].copy(maxLevel = maxOf(encounters[idx].minLevel, mx))
                                                }
                                            },
                                            label = { Text("Nv. máx") },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                        if (encounters.size < 20) {
                            OutlinedButton(
                                onClick = {
                                    encounters.add(EncounterRule(creatures.first().id, 2, 5, 50, chancePercent = 50.0, shinyChancePercent = 1.0))
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Añadir encuentro")
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showEncountersDialog = false }) { Text("Listo") }
            }
        )
    }

    // Resize grid dialog (6x6 to 64x64 preserving existing tiles)
    if (showResizeDialog) {
        var wText by remember { mutableStateOf(width.toString()) }
        var hText by remember { mutableStateOf(height.toString()) }
        val newW = (wText.toIntOrNull() ?: width).coerceIn(GameMap.MIN_SIZE, GameMap.MAX_SIZE)
        val newH = (hText.toIntOrNull() ?: height).coerceIn(GameMap.MIN_SIZE, GameMap.MAX_SIZE)
        val presets = listOf(16 to 12, 24 to 18, 32 to 24, 48 to 32, 64 to 48)

        AlertDialog(
            onDismissRequest = { showResizeDialog = false },
            title = { Text("Tamaño de la cuadrícula") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Elige de ${GameMap.MIN_SIZE}×${GameMap.MIN_SIZE} hasta ${GameMap.MAX_SIZE}×${GameMap.MAX_SIZE}. Las casillas dibujadas se conservan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = wText,
                            onValueChange = { wText = it.filter(Char::isDigit).take(2) },
                            label = { Text("Ancho") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = hText,
                            onValueChange = { hText = it.filter(Char::isDigit).take(2) },
                            label = { Text("Alto") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        presets.forEach { (pw, ph) ->
                            FilterChip(
                                selected = newW == pw && newH == ph,
                                onClick = {
                                    wText = pw.toString()
                                    hText = ph.toString()
                                },
                                label = { Text("${pw}×${ph}") }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (newW != width || newH != height) {
                        pushUndo()
                        val resized = GameMap.resizeTiles(tiles.toIntArray(), width, height, newW, newH)
                        width = newW
                        height = newH
                        tiles.clear()
                        tiles.addAll(resized.toList())
                        portals.removeAll { it.fromX >= newW || it.fromY >= newH }
                        signposts.removeAll { it.x >= newW || it.y >= newH }
                    }
                    showResizeDialog = false
                }) { Text("Aplicar (${newW}×${newH})") }
            },
            dismissButton = {
                TextButton(onClick = { showResizeDialog = false }) { Text("Cancelar") }
            }
        )
    }

    // Custom biome editor dialog
    if (showCustomBiomeDialog) {
        val swatches = listOf(
            "#6D28D9", "#BE185D", "#0E7490", "#A16207", "#66C256",
            "#3E9C48", "#6B7785", "#DCEEFB", "#E2B96E", "#7A4236",
            "#F2DCA0", "#4F6B4E", "#8A8174", "#2C4246"
        )
        AlertDialog(
            onDismissRequest = { showCustomBiomeDialog = false },
            title = { Text("Bioma personalizado") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = customThemeName,
                        onValueChange = { customThemeName = it.take(40) },
                        label = { Text("Nombre del bioma") },
                        placeholder = { Text("Ej: Reino Cristal") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Color base del suelo", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        swatches.forEach { hex ->
                            val selected = customGroundHex.equals(hex, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable { customGroundHex = hex }
                                    .padding(6.dp)
                                    .clip(CircleShape)
                                    .background(parseHexColor(hex))
                                    .border(
                                        width = if (selected) 3.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.3f),
                                        shape = CircleShape
                                    )
                            )
                        }
                    }
                    OutlinedTextField(
                        value = customGroundHex,
                        onValueChange = { raw ->
                            val cleaned = raw.trim().take(7)
                            customGroundHex = if (cleaned.startsWith("#")) cleaned else "#$cleaned".take(7)
                        },
                        label = { Text("Color hex (#RRGGBB)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = { showCustomBiomeDialog = false }) { Text("Listo") }
            }
        )
    }
}

private fun formatPct(value: Double): String =
    if (value % 1.0 == 0.0) value.toInt().toString() else value.toString()

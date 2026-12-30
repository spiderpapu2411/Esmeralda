package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.engine.CreatureSpriteView
import com.example.model.Creature
import com.example.model.ElementType
import com.example.model.MoveData
import com.example.model.SpriteCodec
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreatureEditorScreen(
    initial: Creature,
    onBack: () -> Unit,
    onOpenPixelEditor: (draft: Creature, isBackSlot: Boolean, currentBase64: String?) -> Unit,
    onSave: (Creature) -> Unit,
    onNotify: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()

    var name by remember(initial.id) { mutableStateOf(initial.name) }
    var elementType by remember(initial.id) { mutableStateOf(ElementType.fromKey(initial.elementType)) }
    var hp by remember(initial.id) { mutableIntStateOf(initial.hp) }
    var attack by remember(initial.id) { mutableIntStateOf(initial.attack) }
    var defense by remember(initial.id) { mutableIntStateOf(initial.defense) }
    var speed by remember(initial.id) { mutableIntStateOf(initial.speed) }
    var silhouetteId by remember(initial.id) { mutableIntStateOf(initial.silhouetteId) }
    var frontBase64 by remember(initial.id, initial.frontSpriteBase64) { mutableStateOf(initial.frontSpriteBase64) }
    var backBase64 by remember(initial.id, initial.backSpriteBase64) { mutableStateOf(initial.backSpriteBase64) }
    val moves = remember(initial.id) {
        mutableStateListOf<MoveData>().apply {
            addAll(initial.moves.ifEmpty { listOf(MoveData("Placaje", ElementType.NORMAL.key, 35, 100)) })
        }
    }

    var pickingBackSlot by remember { mutableStateOf(false) }
    var pickingTypeForMoveIdx by remember { mutableStateOf<Int?>(null) }

    // Zero-permission Android Photo Picker (Google Play policy compliant!)
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = SpriteCodec.importFromUri(context, uri, targetSize = SpriteCodec.MAX_IMPORT_SIZE)
                res.onSuccess { encoded ->
                    if (pickingBackSlot) backBase64 = encoded else frontBase64 = encoded
                    onNotify("Imagen convertida a sprite pixel art.")
                }.onFailure {
                    onNotify("No se pudo importar esa imagen.")
                }
            }
        }
    }

    val previewCreature = Creature(
        id = initial.id,
        name = name,
        elementType = elementType.key,
        hp = hp,
        attack = attack,
        defense = defense,
        speed = speed,
        moves = moves.toList(),
        frontSpriteBase64 = frontBase64,
        backSpriteBase64 = backBase64,
        silhouetteId = silhouetteId,
        accentColorHex = elementType.hex
    )

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Volver")
                    }
                },
                title = { Text(if (initial.id.isBlank()) "Nueva criatura" else "Editar criatura") },
                actions = {
                    Button(
                        onClick = {
                            onSave(
                                initial.copy(
                                    name = name.ifBlank { "Criatura" },
                                    elementType = elementType.key,
                                    hp = hp,
                                    attack = attack,
                                    defense = defense,
                                    speed = speed,
                                    moves = moves.toList().ifEmpty { listOf(MoveData()) },
                                    frontSpriteBase64 = frontBase64,
                                    backSpriteBase64 = backBase64,
                                    silhouetteId = silhouetteId,
                                    accentColorHex = elementType.hex
                                )
                            )
                        },
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .testTag("save_creature_button")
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
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Sprite slots card (front + back)
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Ranuras de sprite", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Sube una imagen desde tu galería o píntala píxel a píxel. Si dejas la ranura trasera vacía se usará la frontal.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SpriteSlotCard(
                            label = "Frente",
                            creature = previewCreature,
                            preferBack = false,
                            hasArt = !frontBase64.isNullOrBlank(),
                            onGallery = {
                                pickingBackSlot = false
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            onDraw = {
                                onOpenPixelEditor(previewCreature, false, frontBase64)
                            },
                            onClear = { frontBase64 = null },
                            modifier = Modifier.weight(1f)
                        )
                        SpriteSlotCard(
                            label = "Espalda (opcional)",
                            creature = previewCreature,
                            preferBack = true,
                            hasArt = !backBase64.isNullOrBlank(),
                            onGallery = {
                                pickingBackSlot = true
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            onDraw = {
                                onOpenPixelEditor(previewCreature, true, backBase64 ?: frontBase64)
                            },
                            onClear = { backBase64 = null },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    // Silhouette selector when slot is blank
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Silueta base:", style = MaterialTheme.typography.labelLarge)
                        (0..3).forEach { id ->
                            FilterChip(
                                selected = silhouetteId == id,
                                onClick = { silhouetteId = id },
                                label = { Text("#${id + 1}") }
                            )
                        }
                    }
                    // Quick links to filtered open-license monster sprite searches
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(onClick = { uriHandler.openUri("https://itch.io/game-assets/tag-monster/tag-pixel-art/free") }) {
                            Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Monstruos itch.io")
                        }
                        OutlinedButton(onClick = { uriHandler.openUri("https://opengameart.org/art-search?keys=monster+sprite") }) {
                            Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("OpenGameArt Criaturas")
                        }
                        OutlinedButton(onClick = { uriHandler.openUri("https://kenney.nl/assets") }) {
                            Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Kenney CC0")
                        }
                    }
                }
            }

            // Basic Info
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(40) },
                label = { Text("Nombre de la criatura") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("creature_name_input")
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Tipo elemental (${ElementType.entries.size} tipos)", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ElementType.entries.forEach { type ->
                        FilterChip(
                            selected = elementType == type,
                            onClick = { elementType = type },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(type.color)
                                        .border(0.8.dp, Color.Black.copy(alpha = 0.25f), CircleShape)
                                )
                            },
                            label = { Text(type.label) }
                        )
                    }
                }
            }

            // Base Stats
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Estadísticas base", style = MaterialTheme.typography.titleMedium)
                    StatSlider("PS (Vida)", hp, 20..200) { hp = it }
                    StatSlider("Ataque", attack, 15..160) { attack = it }
                    StatSlider("Defensa", defense, 15..160) { defense = it }
                    StatSlider("Velocidad", speed, 15..160) { speed = it }
                }
            }

            // Moves
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Ataques (${moves.size}/4)", style = MaterialTheme.typography.titleMedium)
                    moves.forEachIndexed { idx, move ->
                        val t = ElementType.fromKey(move.elementType)
                        var powerText by remember(idx, initial.id, move.name) { mutableStateOf(move.power.toString()) }
                        var accText by remember(idx, initial.id, move.name) { mutableStateOf(move.accuracy.toString()) }
                        var ppText by remember(idx, initial.id, move.name) { mutableStateOf(move.pp.toString()) }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(
                                        value = move.name,
                                        onValueChange = { moves[idx] = move.copy(name = it.take(28)) },
                                        label = { Text("Ataque ${idx + 1}") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (moves.size > 1) {
                                        IconButton(onClick = { moves.removeAt(idx) }) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Quitar ataque")
                                        }
                                    }
                                }
                                FilterChip(
                                    selected = true,
                                    onClick = { pickingTypeForMoveIdx = idx },
                                    leadingIcon = {
                                        Box(
                                            modifier = Modifier
                                                .size(12.dp)
                                                .clip(CircleShape)
                                                .background(t.color)
                                                .border(0.8.dp, Color.Black.copy(alpha = 0.25f), CircleShape)
                                        )
                                    },
                                    label = { Text("Tipo: ${t.label} (cambiar)") }
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    OutlinedTextField(
                                        value = powerText,
                                        onValueChange = { raw ->
                                            val digits = raw.filter(Char::isDigit).take(3)
                                            powerText = digits
                                            digits.toIntOrNull()?.let { v ->
                                                moves[idx] = moves[idx].copy(power = v.coerceIn(5, 250))
                                            }
                                        },
                                        label = { Text("Daño") },
                                        supportingText = { Text("5–250") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = accText,
                                        onValueChange = { raw ->
                                            val digits = raw.filter(Char::isDigit).take(3)
                                            accText = digits
                                            digits.toIntOrNull()?.let { v ->
                                                moves[idx] = moves[idx].copy(accuracy = v.coerceIn(1, 100))
                                            }
                                        },
                                        label = { Text("Prec. %") },
                                        supportingText = { Text("1–100") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = ppText,
                                        onValueChange = { raw ->
                                            val digits = raw.filter(Char::isDigit).take(2)
                                            ppText = digits
                                            digits.toIntOrNull()?.let { v ->
                                                moves[idx] = moves[idx].copy(pp = v.coerceIn(1, 99))
                                            }
                                        },
                                        label = { Text("PP / Coste") },
                                        supportingText = { Text("1–99") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                    if (moves.size < 4) {
                        OutlinedButton(
                            onClick = { moves.add(MoveData("Golpe", elementType.key, 45, 95, 15)) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Agregar ataque")
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }

    pickingTypeForMoveIdx?.let { moveIdx ->
        val currentMove = moves.getOrNull(moveIdx)
        if (currentMove != null) {
            AlertDialog(
                onDismissRequest = { pickingTypeForMoveIdx = null },
                title = { Text("Tipo del ataque") },
                text = {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ElementType.entries.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                pair.forEach { option ->
                                    FilterChip(
                                        selected = currentMove.elementType == option.key,
                                        onClick = {
                                            moves[moveIdx] = currentMove.copy(elementType = option.key)
                                            pickingTypeForMoveIdx = null
                                        },
                                        leadingIcon = {
                                            Box(
                                                modifier = Modifier
                                                    .size(10.dp)
                                                    .clip(CircleShape)
                                                    .background(option.color)
                                            )
                                        },
                                        label = { Text(option.label) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { pickingTypeForMoveIdx = null }) { Text("Cerrar") }
                }
            )
        }
    }
}

@Composable
private fun SpriteSlotCard(
    label: String,
    creature: Creature,
    preferBack: Boolean,
    hasArt: Boolean,
    onGallery: () -> Unit,
    onDraw: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(
                1.dp,
                if (hasArt) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                RoundedCornerShape(14.dp)
            )
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Box(
            modifier = Modifier
                .size(92.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.background)
                .clickable(onClick = onDraw),
            contentAlignment = Alignment.Center
        ) {
            CreatureSpriteView(
                creature = creature,
                preferBack = preferBack,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(8.dp)
            )
        }
        Button(
            onClick = onDraw,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Rounded.Brush, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Pintar", style = MaterialTheme.typography.labelSmall)
        }
        OutlinedButton(
            onClick = onGallery,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Galería", style = MaterialTheme.typography.labelSmall)
        }
        if (hasArt) {
            TextButton(onClick = onClear) {
                Text("Quitar", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun StatSlider(label: String, value: Int, range: IntRange, onChange: (Int) -> Unit) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text("$value", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.toInt()) },
            valueRange = range.first.toFloat()..range.last.toFloat()
        )
    }
}

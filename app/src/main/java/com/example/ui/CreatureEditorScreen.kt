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
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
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
import com.example.model.SmartBgSession
import com.example.model.SpriteCodec
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreatureEditorScreen(
    initial: Creature,
    initialShinyFrontBase64: String? = null,
    initialShinyBackBase64: String? = null,
    onBack: () -> Unit,
    onOpenPixelEditor: (draft: Creature, slotKey: String, currentBase64: String?) -> Unit,
    onSave: (creature: Creature, shinyFrontBase64: String?, shinyBackBase64: String?) -> Unit,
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
    var followBase64 by remember(initial.id, initial.followSpriteBase64) { mutableStateOf(initial.followSpriteBase64) }
    var followWalkBase64 by remember(initial.id, initial.followWalkSpriteBase64) { mutableStateOf(initial.followWalkSpriteBase64) }
    var shinyFrontBase64 by remember(initial.id, initialShinyFrontBase64) { mutableStateOf(initialShinyFrontBase64) }
    var shinyBackBase64 by remember(initial.id, initialShinyBackBase64) { mutableStateOf(initialShinyBackBase64) }
    var activeBgSession by remember { mutableStateOf<Triple<String, String, SmartBgSession>?>(null) }
    var sheetCutterSlotKey by remember { mutableStateOf<String?>(null) }
    val moves = remember(initial.id) {
        mutableStateListOf<MoveData>().apply {
            addAll(initial.moves.ifEmpty { listOf(MoveData("Placaje", ElementType.NORMAL.key, 35, 100)) })
        }
    }

    var pickingSlotKey by remember { mutableStateOf("front") }
    var pickingTypeForMoveIdx by remember { mutableStateOf<Int?>(null) }

    fun slotLabelFor(slotKey: String): String = when (slotKey) {
        "back" -> "Sprite de espalda"
        "follow" -> "Seguir 1 (mapa)"
        "follow_walk" -> "Seguir 2 (paso)"
        "shiny_front" -> "Shiny Frontal ✨"
        "shiny_back" -> "Shiny Espalda ✨"
        else -> "Sprite frontal"
    }

    fun maxLenFor(slotKey: String): Int =
        if (slotKey.startsWith("shiny_")) SpriteCodec.MAX_ASSET_BASE64_LENGTH else SpriteCodec.MAX_CREATURE_BASE64_LENGTH

    fun applySlotBase64(slotKey: String, encoded: String) {
        when (slotKey) {
            "back" -> backBase64 = encoded
            "follow" -> followBase64 = encoded
            "follow_walk" -> followWalkBase64 = encoded
            "shiny_front" -> shinyFrontBase64 = encoded
            "shiny_back" -> shinyBackBase64 = encoded
            else -> frontBase64 = encoded
        }
    }

    fun handlePickedUri(uri: android.net.Uri?) {
        if (uri == null) return
        val slotKey = pickingSlotKey
        scope.launch {
            SpriteCodec.createBgSessionFromUri(context, uri, SpriteCodec.MAX_IMPORT_CANVAS)
                .onSuccess { session ->
                    activeBgSession = Triple(slotKey, slotLabelFor(slotKey), session)
                }
                .onFailure { err ->
                    onNotify(err.localizedMessage ?: "No se pudo abrir esa imagen.")
                }
        }
    }

    // Zero-permission Android Photo Picker (Gallery)
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> handlePickedUri(uri) }

    // Zero-permission Storage Access Framework picker (Device Files / Downloads / Drive)
    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> handlePickedUri(uri) }

    fun cleanExisting(slotKey: String, currentB64: String?) {
        if (currentB64.isNullOrBlank()) return
        scope.launch {
            SpriteCodec.createBgSessionFromBase64(currentB64, SpriteCodec.MAX_IMPORT_CANVAS)
                .onSuccess { session ->
                    activeBgSession = Triple(slotKey, "Ajustar fondo — ${slotLabelFor(slotKey)}", session)
                }
                .onFailure { onNotify("No se pudo abrir el editor de fondo.") }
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
        followSpriteBase64 = followBase64,
        followWalkSpriteBase64 = followWalkBase64,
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
                                    followSpriteBase64 = followBase64,
                                    followWalkSpriteBase64 = followWalkBase64,
                                    silhouetteId = silhouetteId,
                                    accentColorHex = elementType.hex
                                ),
                                shinyFrontBase64,
                                shinyBackBase64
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
                    Text("Sprites de combate", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Importa desde Galería o Archivos del celular: antes de guardar verás la vista previa para proteger partes del cuerpo y elegir la resolución (hasta Original / 512 px).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SpriteSlotCard(
                            label = "Frente",
                            creature = previewCreature,
                            overrideBase64 = frontBase64,
                            preferBack = false,
                            hasArt = !frontBase64.isNullOrBlank(),
                            onGallery = {
                                pickingSlotKey = "front"
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            onFiles = {
                                pickingSlotKey = "front"
                                filePicker.launch(arrayOf("image/*"))
                            },
                            onSheet = { sheetCutterSlotKey = "front" },
                            onDraw = {
                                onOpenPixelEditor(previewCreature, "front", frontBase64)
                            },
                            onCleanBg = { cleanExisting("front", frontBase64) },
                            onClear = { frontBase64 = null },
                            modifier = Modifier.weight(1f)
                        )
                        SpriteSlotCard(
                            label = "Espalda",
                            creature = previewCreature,
                            overrideBase64 = backBase64,
                            preferBack = true,
                            hasArt = !backBase64.isNullOrBlank(),
                            onGallery = {
                                pickingSlotKey = "back"
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            onFiles = {
                                pickingSlotKey = "back"
                                filePicker.launch(arrayOf("image/*"))
                            },
                            onSheet = { sheetCutterSlotKey = "back" },
                            onDraw = {
                                onOpenPixelEditor(previewCreature, "back", backBase64 ?: frontBase64)
                            },
                            onCleanBg = { cleanExisting("back", backBase64) },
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
                    // Quick links to 100% free mobile-friendly sprite sites
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(onClick = { uriHandler.openUri("https://kenney.nl/assets") }) {
                            Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Kenney CC0")
                        }
                        OutlinedButton(onClick = { uriHandler.openUri("https://itch.io/game-assets/free/tag-cc0") }) {
                            Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("itch.io Gratis CC0")
                        }
                        OutlinedButton(onClick = { uriHandler.openUri("https://craftpix.net/freebies/") }) {
                            Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("CraftPix Gratis")
                        }
                    }
                }
            }

            // Overworld Follow Sprites card (separate from battle sprite!)
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Sprite al seguirte en el mapa", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Usa un sprite diferente (ej. mini overworld) para cuando esta criatura camine detrás del entrenador fuera de pelea. Si lo dejas vacío usa el frontal.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SpriteSlotCard(
                            label = "Seguir 1",
                            creature = previewCreature,
                            overrideBase64 = followBase64,
                            preferBack = false,
                            hasArt = !followBase64.isNullOrBlank(),
                            onGallery = {
                                pickingSlotKey = "follow"
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            onFiles = {
                                pickingSlotKey = "follow"
                                filePicker.launch(arrayOf("image/*"))
                            },
                            onSheet = { sheetCutterSlotKey = "follow" },
                            onDraw = {
                                onOpenPixelEditor(previewCreature, "follow", followBase64 ?: frontBase64)
                            },
                            onCleanBg = { cleanExisting("follow", followBase64) },
                            onClear = { followBase64 = null },
                            modifier = Modifier.weight(1f)
                        )
                        SpriteSlotCard(
                            label = "Seguir 2 (paso)",
                            creature = previewCreature,
                            overrideBase64 = followWalkBase64,
                            preferBack = false,
                            hasArt = !followWalkBase64.isNullOrBlank(),
                            onGallery = {
                                pickingSlotKey = "follow_walk"
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            onFiles = {
                                pickingSlotKey = "follow_walk"
                                filePicker.launch(arrayOf("image/*"))
                            },
                            onSheet = { sheetCutterSlotKey = "follow_walk" },
                            onDraw = {
                                onOpenPixelEditor(previewCreature, "follow_walk", followWalkBase64 ?: followBase64 ?: frontBase64)
                            },
                            onCleanBg = { cleanExisting("follow_walk", followWalkBase64) },
                            onClear = { followWalkBase64 = null },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Optional separate Shiny Sprites card
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Sprites Shiny ✨ (opcional)", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Personaliza la variante shiny separada con hasta 720 KB por sprite. Si los dejas vacíos, el juego mostrará un brillo dorado con estrellas automáticamente.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SpriteSlotCard(
                            label = "Shiny Frente ✨",
                            creature = previewCreature,
                            overrideBase64 = shinyFrontBase64,
                            preferBack = false,
                            isShinyPreview = true,
                            hasArt = !shinyFrontBase64.isNullOrBlank(),
                            onGallery = {
                                pickingSlotKey = "shiny_front"
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            onFiles = {
                                pickingSlotKey = "shiny_front"
                                filePicker.launch(arrayOf("image/*"))
                            },
                            onSheet = { sheetCutterSlotKey = "shiny_front" },
                            onDraw = {
                                onOpenPixelEditor(previewCreature, "shiny_front", shinyFrontBase64 ?: frontBase64)
                            },
                            onCleanBg = { cleanExisting("shiny_front", shinyFrontBase64) },
                            onClear = { shinyFrontBase64 = null },
                            modifier = Modifier.weight(1f)
                        )
                        SpriteSlotCard(
                            label = "Shiny Espalda ✨",
                            creature = previewCreature,
                            overrideBase64 = shinyBackBase64,
                            preferBack = true,
                            isShinyPreview = true,
                            hasArt = !shinyBackBase64.isNullOrBlank(),
                            onGallery = {
                                pickingSlotKey = "shiny_back"
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            onFiles = {
                                pickingSlotKey = "shiny_back"
                                filePicker.launch(arrayOf("image/*"))
                            },
                            onSheet = { sheetCutterSlotKey = "shiny_back" },
                            onDraw = {
                                onOpenPixelEditor(previewCreature, "shiny_back", shinyBackBase64 ?: backBase64 ?: frontBase64)
                            },
                            onCleanBg = { cleanExisting("shiny_back", shinyBackBase64) },
                            onClear = { shinyBackBase64 = null },
                            modifier = Modifier.weight(1f)
                        )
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

    activeBgSession?.let { (slotKey, dialogTitle, session) ->
        ImageImportDialog(
            title = dialogTitle,
            session = session,
            defaultAutoRemoveBg = true,
            defaultTargetSize = 0, // Keep original resolution by default!
            maxBase64Length = maxLenFor(slotKey),
            onDismiss = { activeBgSession = null },
            onConfirm = { encoded, w, h ->
                applySlotBase64(slotKey, encoded)
                activeBgSession = null
                onNotify("Sprite guardado (${w}×${h} px).")
            }
        )
    }

    sheetCutterSlotKey?.let { slotKey ->
        SpriteSheetCutterDialog(
            title = "Plancha — ${slotLabelFor(slotKey)}",
            defaultAutoRemoveBg = true,
            maxBase64Length = maxLenFor(slotKey),
            initialSlotId = slotKey,
            onDismiss = { sheetCutterSlotKey = null },
            onResult = { _, encoded, w, h ->
                applySlotBase64(slotKey, encoded)
                sheetCutterSlotKey = null
                onNotify("Recorte aplicado (${w}×${h} px).")
            },
            onNotify = onNotify
        )
    }
}

@Composable
private fun SpriteSlotCard(
    label: String,
    creature: Creature,
    overrideBase64: String? = null,
    preferBack: Boolean,
    isShinyPreview: Boolean = false,
    hasArt: Boolean,
    onGallery: () -> Unit,
    onFiles: () -> Unit,
    onSheet: () -> Unit,
    onDraw: () -> Unit,
    onCleanBg: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    val previewTarget = remember(creature, overrideBase64, preferBack) {
        if (!overrideBase64.isNullOrBlank()) {
            creature.copy(frontSpriteBase64 = overrideBase64, backSpriteBase64 = overrideBase64)
        } else creature
    }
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
                creature = previewTarget,
                preferBack = preferBack,
                isShiny = isShinyPreview,
                shinyBase64Override = if (isShinyPreview) overrideBase64 else null,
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
        OutlinedButton(
            onClick = onFiles,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Archivos", style = MaterialTheme.typography.labelSmall)
        }
        OutlinedButton(
            onClick = onSheet,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Rounded.ContentCut, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Plancha", style = MaterialTheme.typography.labelSmall)
        }
        if (hasArt) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                TextButton(onClick = onCleanBg) {
                    Text("Sin fondo", style = MaterialTheme.typography.labelSmall)
                }
                TextButton(onClick = onClear) {
                    Text("Quitar", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                }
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

package com.example.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.engine.drawCharacterSprite
import com.example.engine.drawPixelTile
import com.example.model.Facing
import com.example.model.MapTheme
import com.example.model.SmartBgSession
import com.example.model.SpriteAsset
import com.example.model.SpriteAssetSlots
import com.example.model.SpriteCodec
import com.example.model.SpriteSlotSpec
import com.example.model.TileType
import com.example.model.UiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private data class SpriteResourceLink(
    val title: String,
    val subtitle: String,
    val tag: String,
    val url: String,
    val icon: ImageVector
)

private val freeMobileSpriteResources = listOf(
    SpriteResourceLink(
        title = "Kenney Assets (100% Gratis)",
        subtitle = "PNG listos para descargar desde el celular, dominio público sin pago ni registro",
        tag = "CC0",
        url = "https://kenney.nl/assets",
        icon = Icons.Rounded.Public
    ),
    SpriteResourceLink(
        title = "itch.io — Gratis + CC0",
        subtitle = "Solo packs 100% gratis de dominio público (sin artículos de pago)",
        tag = "Gratis",
        url = "https://itch.io/game-assets/free/tag-cc0",
        icon = Icons.Rounded.Public
    ),
    SpriteResourceLink(
        title = "itch.io — Pixel Art Gratis",
        subtitle = "Monstruos, personajes y decoraciones pixel art con precio $0",
        tag = "Pixel",
        url = "https://itch.io/game-assets/free/tag-pixel-art",
        icon = Icons.Rounded.Public
    ),
    SpriteResourceLink(
        title = "itch.io — Mapas Top-Down Gratis",
        subtitle = "Tilesets retro de pueblos, cuevas, árboles, agua y caminos gratis",
        tag = "Mapas",
        url = "https://itch.io/game-assets/free/tag-top-down",
        icon = Icons.Rounded.Public
    ),
    SpriteResourceLink(
        title = "OpenGameArt — Búsqueda CC0",
        subtitle = "Filtra por 2D Art + CC0 desde el navegador del celular (100% gratis)",
        tag = "Filtro",
        url = "https://opengameart.org/art-search-advanced",
        icon = Icons.Rounded.Public
    ),
    SpriteResourceLink(
        title = "CraftPix — Sección Freebies",
        subtitle = "Solo packs gratuitos de CraftPix optimizados para juegos móviles en PNG",
        tag = "Móvil",
        url = "https://craftpix.net/freebies/",
        icon = Icons.Rounded.Public
    ),
    SpriteResourceLink(
        title = "Lospec Palettes",
        subtitle = "Paletas retro 16-bit gratuitas para tus dibujos pixel art",
        tag = "Paletas",
        url = "https://lospec.com/palette-list",
        icon = Icons.Rounded.Palette
    ),
    SpriteResourceLink(
        title = "Pixilart (Editor móvil)",
        subtitle = "Dibuja y descarga PNG desde el navegador del celular",
        tag = "Editor",
        url = "https://www.pixilart.com/draw",
        icon = Icons.Rounded.Brush
    )
)

@Composable
fun GraphicsTab(
    assetsState: UiState<List<SpriteAsset>>,
    onOpenPixelEditor: (slot: SpriteSlotSpec, currentBase64: String?) -> Unit,
    onSaveAsset: (slot: SpriteSlotSpec, base64: String, label: String, walkable: Boolean?) -> Unit,
    onResetAsset: (slot: SpriteSlotSpec) -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    var pendingSlot by remember { mutableStateOf<SpriteSlotSpec?>(null) }
    var pendingMeta by remember { mutableStateOf<Pair<String, Boolean?>>("" to null) }
    var customUrl by remember { mutableStateOf("") }
    var editingCustomTile by remember { mutableStateOf<Triple<SpriteSlotSpec, String, Boolean>?>(null) }
    var activeBgSession by remember { mutableStateOf<Triple<SpriteSlotSpec, Pair<String, Boolean?>, SmartBgSession>?>(null) }
    var showSheetCutter by remember { mutableStateOf(false) }

    fun handlePickedUri(uri: android.net.Uri?) {
        val slot = pendingSlot
        val meta = pendingMeta
        pendingSlot = null
        if (uri != null && slot != null) {
            scope.launch {
                SpriteCodec.createBgSessionFromUri(context, uri, SpriteCodec.MAX_IMPORT_CANVAS)
                    .onSuccess { session ->
                        activeBgSession = Triple(slot, meta, session)
                    }
                    .onFailure { err ->
                        onNotify(err.localizedMessage ?: "No se pudo abrir la imagen.")
                    }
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

    fun openBgAdjusterForExisting(slot: SpriteSlotSpec, currentB64: String, label: String, walkable: Boolean?) {
        scope.launch {
            SpriteCodec.createBgSessionFromBase64(currentB64, SpriteCodec.MAX_IMPORT_CANVAS)
                .onSuccess { session ->
                    activeBgSession = Triple(slot, label to walkable, session)
                }
                .onFailure { onNotify("No se pudo abrir el editor de fondo.") }
        }
    }

    when (assetsState) {
        is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        is UiState.Error -> Box(Modifier.fillMaxWidth().padding(16.dp)) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.14f))) {
                Text(assetsState.message, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp))
            }
        }
        is UiState.Success -> {
            val assetMap = remember(assetsState.data) {
                assetsState.data.associateBy { it.id }
            }
            val customCount = assetMap.size

            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item(key = "header") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Estudio de Sprites, Objetos y Animaciones",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "Importa desde Galería, Archivos o recorta planchas completas con varios sprites en una sola imagen. ($customCount guardados)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.88f)
                            )
                            Spacer(Modifier.height(2.dp))
                            Button(
                                onClick = { showSheetCutter = true },
                                modifier = Modifier.fillMaxWidth().testTag("open_sheet_cutter_button")
                            ) {
                                Icon(Icons.Rounded.ContentCut, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Recortar plancha de sprites")
                            }
                        }
                    }
                }

                // --- 1. ANIMACIÓN AL CAMINAR ---
                item(key = "sec_walk_anim") {
                    SectionLabel("Animación al caminar (Sprite 1, 2 y 3)")
                }
                item(key = "walk_anim_preview") {
                    AnimationPreviewCard(
                        title = "Vista previa al caminar",
                        frameIds = listOf(
                            SpriteAssetSlots.PLAYER_ASSET_ID,
                            SpriteAssetSlots.PLAYER_WALK_1_ID,
                            SpriteAssetSlots.PLAYER_WALK_2_ID
                        ),
                        assetMap = assetMap,
                        icon = Icons.Rounded.DirectionsWalk,
                        showSphereArc = false
                    )
                }
                items(SpriteAssetSlots.playerWalkSlots, key = { it.id }) { slot ->
                    SpriteAssetRow(
                        slot = slot,
                        customBase64 = assetMap[slot.id]?.spriteBase64,
                        onPaint = { onOpenPixelEditor(slot, assetMap[slot.id]?.spriteBase64) },
                        onImport = {
                            pendingSlot = slot
                            pendingMeta = slot.label to null
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        onImportFile = {
                            pendingSlot = slot
                            pendingMeta = slot.label to null
                            filePicker.launch(arrayOf("image/*"))
                        },
                        onCleanBg = assetMap[slot.id]?.spriteBase64?.let { currentB64 ->
                            { openBgAdjusterForExisting(slot, currentB64, slot.label, null) }
                        },
                        onReset = { onResetAsset(slot) }
                    )
                }

                // --- 2. ANIMACIÓN DE COMBATE / LANZAR ESFERA ---
                item(key = "sec_throw_anim") {
                    SectionLabel("Animación antes de pelear (Lanzar esfera)")
                }
                item(key = "throw_anim_preview") {
                    AnimationPreviewCard(
                        title = "Vista previa al lanzar esfera",
                        frameIds = listOf(
                            SpriteAssetSlots.PLAYER_THROW_1_ID,
                            SpriteAssetSlots.PLAYER_THROW_2_ID,
                            SpriteAssetSlots.PLAYER_THROW_3_ID
                        ),
                        assetMap = assetMap,
                        icon = Icons.Rounded.SportsEsports,
                        showSphereArc = true
                    )
                }
                items(SpriteAssetSlots.battleThrowSlots, key = { it.id }) { slot ->
                    SpriteAssetRow(
                        slot = slot,
                        customBase64 = assetMap[slot.id]?.spriteBase64,
                        onPaint = { onOpenPixelEditor(slot, assetMap[slot.id]?.spriteBase64) },
                        onImport = {
                            pendingSlot = slot
                            pendingMeta = slot.label to null
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        onImportFile = {
                            pendingSlot = slot
                            pendingMeta = slot.label to null
                            filePicker.launch(arrayOf("image/*"))
                        },
                        onCleanBg = assetMap[slot.id]?.spriteBase64?.let { currentB64 ->
                            { openBgAdjusterForExisting(slot, currentB64, slot.label, null) }
                        },
                        onReset = { onResetAsset(slot) }
                    )
                }

                // --- 3. OBJETOS PERSONALIZADOS PARA EL MAPA ---
                item(key = "sec_custom_objects") {
                    SectionLabel("Objetos propios para el mapa (9 ranuras)")
                }
                item(key = "custom_objects_intro") {
                    Text(
                        text = "Crea tus propios árboles, rocas, carteles, cofres, alfombras o muebles. Elige si son sólidos o caminables y aparecerán automáticamente en el Editor de Mapas.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 2.dp)
                    )
                }
                items(SpriteAssetSlots.customTileSlots, key = { it.id }) { slot ->
                    val saved = assetMap[slot.id]
                    val currentLabel = saved?.label?.ifBlank { slot.label } ?: slot.label
                    val currentWalkable = saved?.walkable ?: slot.defaultWalkable
                    CustomObjectRow(
                        slot = slot,
                        label = currentLabel,
                        walkable = currentWalkable,
                        customBase64 = saved?.spriteBase64,
                        onEditMeta = { editingCustomTile = Triple(slot, currentLabel, currentWalkable) },
                        onToggleWalkable = {
                            val b64 = saved?.spriteBase64
                            if (!b64.isNullOrBlank()) {
                                onSaveAsset(slot, b64, currentLabel, !currentWalkable)
                            } else {
                                onNotify("Primero dibuja o importa una imagen para guardar este objeto.")
                            }
                        },
                        onPaint = { onOpenPixelEditor(slot.copy(label = currentLabel, defaultWalkable = currentWalkable), saved?.spriteBase64) },
                        onImport = {
                            pendingSlot = slot
                            pendingMeta = currentLabel to currentWalkable
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        onImportFile = {
                            pendingSlot = slot
                            pendingMeta = currentLabel to currentWalkable
                            filePicker.launch(arrayOf("image/*"))
                        },
                        onCleanBg = saved?.spriteBase64?.let { currentB64 ->
                            { openBgAdjusterForExisting(slot, currentB64, currentLabel, currentWalkable) }
                        },
                        onReset = { onResetAsset(slot) }
                    )
                }

                // --- 4. ENLACES 100% GRATIS PARA MÓVIL ---
                item(key = "sec_resources") {
                    SectionLabel("Páginas 100% gratis para celular")
                }
                item(key = "resources_intro") {
                    Text(
                        text = "Todos estos enlaces apuntan a secciones gratuitas con PNGs descargables desde el móvil (sin incluir sprites comerciales por derechos de autor).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 2.dp)
                    )
                }
                items(freeMobileSpriteResources, key = { it.url }) { resource ->
                    ResourceLinkRow(
                        item = resource,
                        onOpen = {
                            try {
                                uriHandler.openUri(resource.url)
                            } catch (_: Exception) {
                                onNotify("No se pudo abrir el enlace.")
                            }
                        }
                    )
                }
                item(key = "custom_url_card") {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Abrir tu propio enlace (https://)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = customUrl,
                                    onValueChange = { customUrl = it.trim().take(240) },
                                    placeholder = { Text("https://tu-sitio-favorito.com") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = {
                                        val cleaned = customUrl.trim()
                                        if (cleaned.startsWith("https://")) {
                                            try {
                                                uriHandler.openUri(cleaned)
                                            } catch (_: Exception) {
                                                onNotify("No se pudo abrir ese enlace.")
                                            }
                                        } else {
                                            onNotify("Usa un enlace seguro que empiece con https://")
                                        }
                                    },
                                    modifier = Modifier.testTag("open_custom_url_button")
                                ) {
                                    Icon(Icons.Rounded.OpenInNew, contentDescription = "Abrir enlace", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }

                // --- 5. TERRENO BASE ---
                item(key = "sec_tiles") {
                    SectionLabel("Terreno base (16×16 retro)")
                }
                items(SpriteAssetSlots.tileSlots, key = { it.id }) { slot ->
                    SpriteAssetRow(
                        slot = slot,
                        customBase64 = assetMap[slot.id]?.spriteBase64,
                        onPaint = { onOpenPixelEditor(slot, assetMap[slot.id]?.spriteBase64) },
                        onImport = {
                            pendingSlot = slot
                            pendingMeta = slot.label to null
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        onImportFile = {
                            pendingSlot = slot
                            pendingMeta = slot.label to null
                            filePicker.launch(arrayOf("image/*"))
                        },
                        onCleanBg = assetMap[slot.id]?.spriteBase64?.let { currentB64 ->
                            { openBgAdjusterForExisting(slot, currentB64, slot.label, null) }
                        },
                        onReset = { onResetAsset(slot) }
                    )
                }

                // --- 6. NPCS Y ENTRENADORES ---
                item(key = "sec_npcs") {
                    SectionLabel("Personas y Entrenadores")
                }
                items(SpriteAssetSlots.npcSlots, key = { it.id }) { slot ->
                    SpriteAssetRow(
                        slot = slot,
                        customBase64 = assetMap[slot.id]?.spriteBase64,
                        onPaint = { onOpenPixelEditor(slot, assetMap[slot.id]?.spriteBase64) },
                        onImport = {
                            pendingSlot = slot
                            pendingMeta = slot.label to null
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        onImportFile = {
                            pendingSlot = slot
                            pendingMeta = slot.label to null
                            filePicker.launch(arrayOf("image/*"))
                        },
                        onCleanBg = assetMap[slot.id]?.spriteBase64?.let { currentB64 ->
                            { openBgAdjusterForExisting(slot, currentB64, slot.label, null) }
                        },
                        onReset = { onResetAsset(slot) }
                    )
                }

                item(key = "bottom_spacer") {
                    Spacer(Modifier.height(24.dp))
                }
            }

            // Dialog to rename custom object & toggle walkable
            editingCustomTile?.let { (slot, initialName, initialWalkable) ->
                var labelText by remember(slot.id) { mutableStateOf(initialName) }
                var walkable by remember(slot.id) { mutableStateOf(initialWalkable) }
                val existingB64 = assetMap[slot.id]?.spriteBase64
                AlertDialog(
                    onDismissRequest = { editingCustomTile = null },
                    title = { Text("Editar objeto propio") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = labelText,
                                onValueChange = { labelText = it.take(28) },
                                label = { Text("Nombre (ej: Cofre, Cartel, Roca)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = !walkable,
                                    onClick = { walkable = false },
                                    label = { Text("Sólido (bloquea)") }
                                )
                                FilterChip(
                                    selected = walkable,
                                    onClick = { walkable = true },
                                    label = { Text("Caminable (suelo)") }
                                )
                            }
                        }
                    },
                    confirmButton = {
                        Button(onClick = {
                            if (!existingB64.isNullOrBlank()) {
                                onSaveAsset(slot, existingB64, labelText.trim().ifBlank { slot.label }, walkable)
                            } else {
                                onNotify("Ahora toca Pintar o Galería para crear su imagen.")
                            }
                            editingCustomTile = null
                        }) { Text("Guardar") }
                    },
                    dismissButton = {
                        TextButton(onClick = { editingCustomTile = null }) { Text("Cancelar") }
                    }
                )
            }

            activeBgSession?.let { (slot, meta, session) ->
                val (label, walkable) = meta
                val stripDefault = slot.category != SpriteAssetSlots.CATEGORY_TILE
                ImageImportDialog(
                    title = "Ajustar — ${label.ifBlank { slot.label }}",
                    session = session,
                    defaultAutoRemoveBg = stripDefault,
                    defaultTargetSize = 0, // Keep original resolution by default!
                    maxBase64Length = SpriteCodec.MAX_ASSET_BASE64_LENGTH,
                    onDismiss = { activeBgSession = null },
                    onConfirm = { b64, w, h ->
                        onSaveAsset(slot, b64, label.ifBlank { slot.label }, walkable)
                        activeBgSession = null
                        onNotify("${label.ifBlank { slot.label }} guardado (${w}×${h} px).")
                    }
                )
            }

            if (showSheetCutter) {
                val allSlots = remember(assetMap) {
                    buildList {
                        addAll(SpriteAssetSlots.playerWalkSlots)
                        addAll(SpriteAssetSlots.battleThrowSlots)
                        addAll(SpriteAssetSlots.customTileSlots.map { s ->
                            s.copy(label = assetMap[s.id]?.label?.ifBlank { s.label } ?: s.label)
                        })
                        addAll(SpriteAssetSlots.tileSlots)
                        addAll(SpriteAssetSlots.npcSlots)
                    }
                }
                SpriteSheetCutterDialog(
                    title = "Recortar plancha de sprites",
                    defaultAutoRemoveBg = true,
                    maxBase64Length = SpriteCodec.MAX_ASSET_BASE64_LENGTH,
                    slotChoices = allSlots.map { it.id to it.label },
                    initialSlotId = SpriteAssetSlots.PLAYER_ASSET_ID,
                    onDismiss = { showSheetCutter = false },
                    onResult = { slotId, b64, w, h ->
                        val spec = allSlots.firstOrNull { it.id == slotId } ?: SpriteAssetSlots.playerSlot
                        val walkable = if (spec.category == SpriteAssetSlots.CATEGORY_CUSTOM_TILE) {
                            assetMap[spec.id]?.walkable ?: spec.defaultWalkable
                        } else null
                        onSaveAsset(spec, b64, spec.label, walkable)
                        showSheetCutter = false
                        onNotify("${spec.label} recortado y guardado (${w}×${h} px).")
                    },
                    onNotify = onNotify
                )
            }
        }
    }
}

@Composable
private fun AnimationPreviewCard(
    title: String,
    frameIds: List<String>,
    assetMap: Map<String, SpriteAsset>,
    icon: ImageVector,
    showSphereArc: Boolean
) {
    var frameIdx by remember { mutableIntStateOf(0) }
    LaunchedEffect(frameIds) {
        while (true) {
            delay(300)
            frameIdx = (frameIdx + 1) % frameIds.size
        }
    }
    val bitmaps = remember(assetMap, frameIds) {
        frameIds.map { SpriteCodec.decodeBase64ToImageBitmap(assetMap[it]?.spriteBase64) }
    }
    val currentBmp = bitmaps.getOrNull(frameIdx) ?: bitmaps.firstOrNull { it != null }
    val filledCount = bitmaps.count { it != null }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
                    if (currentBmp != null) {
                        val side = minOf(size.width, size.height).roundToInt().coerceAtLeast(1)
                        val ox = ((size.width - side) / 2f).roundToInt()
                        val oy = ((size.height - side) / 2f).roundToInt()
                        drawImage(
                            image = currentBmp,
                            dstOffset = IntOffset(ox, oy),
                            dstSize = IntSize(side, side),
                            filterQuality = FilterQuality.None
                        )
                    } else {
                        drawCharacterSprite(
                            left = 0f,
                            top = 0f,
                            tileSize = size.width,
                            facing = Facing.DOWN,
                            styleId = 0,
                            bobOffset = if (frameIdx == 1) -size.height * 0.06f else 0f,
                            stepPhase = frameIdx % 2
                        )
                    }
                    if (showSphereArc && frameIdx == 2) {
                        drawCircle(
                            color = Color(0xFFEF4444),
                            radius = size.minDimension * 0.14f,
                            center = Offset(size.width * 0.78f, size.height * 0.25f)
                        )
                        drawCircle(
                            color = Color.White,
                            radius = size.minDimension * 0.06f,
                            center = Offset(size.width * 0.78f, size.height * 0.25f)
                        )
                    }
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                Text(
                    "Frame ${frameIdx + 1}/${frameIds.size} · $filledCount/${frameIds.size} sprites personalizados",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun CustomObjectRow(
    slot: SpriteSlotSpec,
    label: String,
    walkable: Boolean,
    customBase64: String?,
    onEditMeta: () -> Unit,
    onToggleWalkable: () -> Unit,
    onPaint: () -> Unit,
    onImport: () -> Unit,
    onImportFile: () -> Unit,
    onCleanBg: (() -> Unit)?,
    onReset: () -> Unit
) {
    val customBitmap = remember(customBase64) { SpriteCodec.decodeBase64ToImageBitmap(customBase64) }
    val isCustom = !customBase64.isNullOrBlank()

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("custom_obj_${slot.id}")
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .border(
                            width = if (isCustom) 2.dp else 1.dp,
                            color = if (isCustom) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            shape = RoundedCornerShape(12.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize().padding(4.dp)) {
                        drawPixelTile(
                            tile = TileType.GRASS,
                            theme = MapTheme.EMERALD,
                            left = 0f,
                            top = 0f,
                            tileSize = size.width
                        )
                        if (customBitmap != null) {
                            drawImage(
                                image = customBitmap,
                                dstOffset = IntOffset.Zero,
                                dstSize = IntSize(size.width.roundToInt().coerceAtLeast(1), size.height.roundToInt().coerceAtLeast(1)),
                                filterQuality = FilterQuality.None
                            )
                        }
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(label, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        if (walkable) "Caminable · Ranura mapa #${(slot.customTileIndex ?: 0) + 1}"
                        else "Sólido · Ranura mapa #${(slot.customTileIndex ?: 0) + 1}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isCustom) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onEditMeta) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Renombrar $label")
                }
                FilledTonalIconButton(onClick = onPaint) {
                    Icon(Icons.Rounded.Brush, contentDescription = "Pintar $label")
                }
                IconButton(onClick = onImport) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = "Galería para $label")
                }
                IconButton(onClick = onImportFile) {
                    Icon(Icons.Rounded.FolderOpen, contentDescription = "Archivos para $label")
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = walkable,
                    onClick = onToggleWalkable,
                    label = { Text(if (walkable) "Caminable" else "Sólido", style = MaterialTheme.typography.labelSmall) }
                )
                if (onCleanBg != null) {
                    FilterChip(
                        selected = false,
                        onClick = onCleanBg,
                        leadingIcon = { Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(14.dp)) },
                        label = { Text("Quitar fondo", style = MaterialTheme.typography.labelSmall) }
                    )
                }
                if (isCustom) {
                    TextButton(onClick = onReset) {
                        Text("Borrar", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 10.dp, bottom = 2.dp, start = 2.dp)
    )
}

@Composable
private fun ResourceLinkRow(
    item: SpriteResourceLink,
    onOpen: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onOpen)
            .testTag("resource_link_${item.title.lowercase().replace(" ", "_")}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = item.tag,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Rounded.OpenInNew,
                contentDescription = "Abrir ${item.title}",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .padding(start = 8.dp)
                    .size(20.dp)
            )
        }
    }
}

@Composable
private fun SpriteAssetRow(
    slot: SpriteSlotSpec,
    customBase64: String?,
    onPaint: () -> Unit,
    onImport: () -> Unit,
    onImportFile: () -> Unit,
    onCleanBg: (() -> Unit)?,
    onReset: () -> Unit
) {
    val customBitmap = remember(customBase64) { SpriteCodec.decodeBase64ToImageBitmap(customBase64) }
    val isCustom = !customBase64.isNullOrBlank()

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("asset_card_${slot.id}")
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .border(
                            width = if (isCustom) 2.dp else 1.dp,
                            color = if (isCustom) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            shape = RoundedCornerShape(12.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(if (slot.tileType != null) 2.dp else 6.dp)
                    ) {
                        val tile = slot.tileType
                        if (tile != null) {
                            drawPixelTile(
                                tile = tile,
                                theme = MapTheme.EMERALD,
                                left = 0f,
                                top = 0f,
                                tileSize = size.width,
                                customBitmap = customBitmap
                            )
                        } else {
                            drawPixelTile(
                                tile = TileType.GRASS,
                                theme = MapTheme.EMERALD,
                                left = 0f,
                                top = 0f,
                                tileSize = size.width
                            )
                            drawCharacterSprite(
                                left = 0f,
                                top = 0f,
                                tileSize = size.width,
                                facing = Facing.DOWN,
                                styleId = slot.characterStyleId ?: 0,
                                customBitmap = customBitmap
                            )
                        }
                    }
                }

                Spacer(Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = slot.label,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = slot.description,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isCustom) "Personalizado" else "Retro por defecto",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isCustom) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
                    )
                }

                FilledTonalIconButton(
                    onClick = onPaint,
                    modifier = Modifier.testTag("asset_paint_${slot.id}")
                ) {
                    Icon(Icons.Rounded.Brush, contentDescription = "Pintar ${slot.label}")
                }

                IconButton(
                    onClick = onImport,
                    modifier = Modifier.testTag("asset_gallery_${slot.id}")
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = "Galería para ${slot.label}")
                }

                IconButton(
                    onClick = onImportFile,
                    modifier = Modifier.testTag("asset_file_${slot.id}")
                ) {
                    Icon(Icons.Rounded.FolderOpen, contentDescription = "Archivos para ${slot.label}")
                }

                if (isCustom) {
                    IconButton(
                        onClick = onReset,
                        modifier = Modifier.testTag("asset_reset_${slot.id}")
                    ) {
                        Icon(
                            Icons.Rounded.RestartAlt,
                            contentDescription = "Restaurar ${slot.label}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            if (isCustom && onCleanBg != null) {
                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                ) {
                    FilterChip(
                        selected = false,
                        onClick = onCleanBg,
                        leadingIcon = { Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(14.dp)) },
                        label = { Text("Re-analizar y quitar fondo", style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
        }
    }
}

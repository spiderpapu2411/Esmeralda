package com.example.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.engine.drawCharacterSprite
import com.example.engine.drawPixelTile
import com.example.model.Facing
import com.example.model.MapTheme
import com.example.model.SpriteAsset
import com.example.model.SpriteAssetSlots
import com.example.model.SpriteCodec
import com.example.model.SpriteSlotSpec
import com.example.model.TileType
import com.example.model.UiState
import kotlinx.coroutines.launch

private data class SpriteResourceLink(
    val title: String,
    val subtitle: String,
    val tag: String,
    val url: String,
    val icon: ImageVector
)

private val openSpriteResources = listOf(
    SpriteResourceLink(
        title = "itch.io — Monstruos Pixel Art",
        subtitle = "Búsqueda directa de criaturas estilo RPG listas para descargar gratis",
        tag = "Criaturas",
        url = "https://itch.io/game-assets/tag-monster/tag-pixel-art/free",
        icon = Icons.Rounded.Public
    ),
    SpriteResourceLink(
        title = "itch.io — Tilesets Top-Down",
        subtitle = "Mapas retro, pueblos, cuevas, árboles y personajes que caminan",
        tag = "Mapas",
        url = "https://itch.io/game-assets/free/tag-top-down",
        icon = Icons.Rounded.Public
    ),
    SpriteResourceLink(
        title = "OpenGameArt — Tilesets 2D RPG",
        subtitle = "Búsqueda filtrada de baldosas de hierba, agua, casas y biomas (CC0/CC-BY)",
        tag = "Tiles",
        url = "https://opengameart.org/art-search?keys=rpg+tileset+2d",
        icon = Icons.Rounded.Public
    ),
    SpriteResourceLink(
        title = "OpenGameArt — Sprites de Monstruos",
        subtitle = "Búsqueda filtrada de criaturas y batallas por turnos de uso libre",
        tag = "Sprites",
        url = "https://opengameart.org/art-search?keys=monster+sprite",
        icon = Icons.Rounded.Public
    ),
    SpriteResourceLink(
        title = "Kenney Assets (CC0)",
        subtitle = "Gráficos 2D, tilesets y UI de dominio público sin atribución",
        tag = "CC0",
        url = "https://kenney.nl/assets",
        icon = Icons.Rounded.Public
    ),
    SpriteResourceLink(
        title = "Lospec Palettes",
        subtitle = "Paletas retro 16-bit y tonos esmeralda para inspirar tus dibujos",
        tag = "Paletas",
        url = "https://lospec.com/palette-list",
        icon = Icons.Rounded.Palette
    ),
    SpriteResourceLink(
        title = "Piskel",
        subtitle = "Editor pixel art gratuito en navegador para exportar PNG",
        tag = "Editor",
        url = "https://www.piskelapp.com/",
        icon = Icons.Rounded.Brush
    ),
    SpriteResourceLink(
        title = "Pixilart",
        subtitle = "Crea sprites en lienzos grandes desde el navegador y baja PNG",
        tag = "Editor",
        url = "https://www.pixilart.com/draw",
        icon = Icons.Rounded.Brush
    )
)

@Composable
fun GraphicsTab(
    assetsState: UiState<List<SpriteAsset>>,
    onOpenPixelEditor: (slot: SpriteSlotSpec, currentBase64: String?) -> Unit,
    onSaveAsset: (slot: SpriteSlotSpec, base64: String) -> Unit,
    onResetAsset: (slot: SpriteSlotSpec) -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    var pendingSlot by remember { mutableStateOf<SpriteSlotSpec?>(null) }
    var customUrl by remember { mutableStateOf("") }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val slot = pendingSlot
        pendingSlot = null
        if (uri != null && slot != null) {
            scope.launch {
                val stripBg = slot.category != SpriteAssetSlots.CATEGORY_TILE
                val targetSize = if (slot.category == SpriteAssetSlots.CATEGORY_TILE) 48 else 64
                val result = SpriteCodec.importFromUri(
                    context = context,
                    uri = uri,
                    targetSize = targetSize,
                    removeSolidBg = stripBg
                )
                result.onSuccess { b64 ->
                    onSaveAsset(slot, b64)
                }.onFailure { err ->
                    onNotify(err.localizedMessage ?: "No se pudo importar la imagen.")
                }
            }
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
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Sprites y tiles editables (hasta 64×64)",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "Pinta con lienzos de 24×24 hasta 64×64 con zoom, o importa PNGs desde tu galería. ($customCount personalizados)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.88f)
                            )
                        }
                    }
                }

                item(key = "sec_resources") {
                    SectionLabel("Bancos de sprites y herramientas")
                }

                item(key = "resources_intro") {
                    Text(
                        text = "Por derechos de autor la app no incluye sprites comerciales. Descarga gráficos libres o crea los tuyos aquí, y luego impórtalos con el botón Galería:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 2.dp)
                    )
                }

                items(openSpriteResources, key = { it.url }) { resource ->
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

                item(key = "sec_player") {
                    SectionLabel("Protagonista")
                }

                item(key = SpriteAssetSlots.playerSlot.id) {
                    val slot = SpriteAssetSlots.playerSlot
                    SpriteAssetRow(
                        slot = slot,
                        customBase64 = assetMap[slot.id]?.spriteBase64,
                        onPaint = { onOpenPixelEditor(slot, assetMap[slot.id]?.spriteBase64) },
                        onImport = {
                            pendingSlot = slot
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        onReset = { onResetAsset(slot) }
                    )
                }

                item(key = "sec_tiles") {
                    SectionLabel("Terreno y Tiles (16×16 retro)")
                }

                items(SpriteAssetSlots.tileSlots, key = { it.id }) { slot ->
                    SpriteAssetRow(
                        slot = slot,
                        customBase64 = assetMap[slot.id]?.spriteBase64,
                        onPaint = { onOpenPixelEditor(slot, assetMap[slot.id]?.spriteBase64) },
                        onImport = {
                            pendingSlot = slot
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        onReset = { onResetAsset(slot) }
                    )
                }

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
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        onReset = { onResetAsset(slot) }
                    )
                }

                item(key = "bottom_spacer") {
                    Spacer(Modifier.height(24.dp))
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
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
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
                    text = if (isCustom) "Personalizado" else "Retro 16×16",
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
    }
}

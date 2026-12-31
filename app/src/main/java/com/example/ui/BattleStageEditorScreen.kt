package com.example.ui

import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.findActivity
import com.example.engine.CreatureSpriteView
import com.example.model.BattleLayout
import com.example.model.Creature
import com.example.model.GameMap
import com.example.model.GameProject
import com.example.model.SpriteAssetSlots
import com.example.model.SpriteCodec
import com.example.ui.theme.DialogBorderDark
import com.example.ui.theme.DialogCream
import com.example.ui.theme.DialogInk
import com.example.ui.theme.HpGreen
import com.example.ui.theme.PixelDisplayFont
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private enum class StageScope { MAP, THEME }

/**
 * Interactive drag-and-drop battle stage editor in landscape orientation so creators
 * can position enemy/player sprites & HP plates directly on screen without typing coordinates,
 * tweak scales with sliders, and upload a custom battle background per map or per biome.
 */
@Composable
fun BattleStageEditorScreen(
    project: GameProject,
    map: GameMap,
    creatures: List<Creature>,
    customAssets: Map<String, String>,
    onBack: () -> Unit,
    onSaveMapLayout: (BattleLayout) -> Unit,
    onSaveThemeLayout: (themeKey: String, BattleLayout) -> Unit,
    onSaveBgAsset: (assetId: String, label: String, base64: String) -> Unit,
    onResetBgAsset: (assetId: String, label: String) -> Unit,
    onNotify: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val activity = remember(context) { context.findActivity() }
    val density = LocalDensity.current

    // Landscape orientation matches the live battle screen 1:1
    DisposableEffect(activity) {
        val previous = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        onDispose { activity?.requestedOrientation = previous }
    }

    var editScope by remember(map.id) { mutableStateOf(StageScope.MAP) }
    var showPanel by remember { mutableStateOf(false) }

    val mapLayoutInit = remember(map.id, map.battleLayout) {
        map.resolvedBattleLayout(project.themeBattleLayouts)
    }
    val themeLayoutInit = remember(map.theme, project.themeBattleLayouts) {
        BattleLayout.fromMap(project.themeBattleLayouts?.get(map.theme))
    }

    var layout by remember(editScope, map.id) {
        mutableStateOf(if (editScope == StageScope.MAP) mapLayoutInit else themeLayoutInit)
    }

    val mapBgId = SpriteAssetSlots.battleBgMapAssetId(map.id)
    val themeBgId = SpriteAssetSlots.battleBgThemeAssetId(map.theme)
    val activeBgAssetId = if (editScope == StageScope.MAP) mapBgId else themeBgId
    val activeBgLabel = if (editScope == StageScope.MAP) "Fondo ${map.name}" else "Fondo bioma ${map.displayThemeLabel()}"
    val resolvedBgBase64 = if (editScope == StageScope.MAP) {
        customAssets[mapBgId] ?: customAssets[themeBgId]
    } else {
        customAssets[themeBgId]
    }
    val customBgBitmap = remember(resolvedBgBase64) {
        SpriteCodec.decodeBase64ToImageBitmap(resolvedBgBase64)
    }
    val hasOwnBg = !customAssets[activeBgAssetId].isNullOrBlank()

    fun importBg(uri: android.net.Uri?) {
        if (uri == null) return
        scope.launch {
            SpriteCodec.encodeBattleBgFromUri(context, uri)
                .onSuccess { b64 ->
                    onSaveBgAsset(activeBgAssetId, activeBgLabel, b64)
                }
                .onFailure { err ->
                    onNotify(err.localizedMessage ?: "No se pudo cargar el fondo.")
                }
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> importBg(uri) }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> importBg(uri) }

    val sampleEnemy = remember(creatures) { creatures.getOrNull(1) ?: creatures.firstOrNull() }
    val samplePlayer = remember(creatures) { creatures.firstOrNull() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A1410))
    ) {
        // Fullscreen draggable battle preview stage
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val stageW = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
            val stageH = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)

            if (customBgBitmap != null) {
                Image(
                    bitmap = customBgBitmap,
                    contentDescription = "Fondo personalizado de pelea",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Image(
                    painter = painterResource(R.drawable.img_battle_bg_meadow),
                    contentDescription = "Fondo de arena por defecto",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Bottom menu safe-zone silhouette so creators see where command bar sits
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .height(102.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.Black.copy(alpha = 0.42f))
                    .border(1.5.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "Zona de diálogos y botones de combate",
                    color = Color.White.copy(alpha = 0.72f),
                    fontFamily = PixelDisplayFont,
                    fontSize = 8.sp
                )
            }

            // 1. Draggable Enemy Sprite
            val enemySizeDp = (126f * layout.enemyScale).dp
            val enemySizePx = with(density) { enemySizeDp.toPx() }
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (layout.enemyX * stageW - enemySizePx / 2f).roundToInt(),
                            (layout.enemyY * stageH - enemySizePx / 2f).roundToInt()
                        )
                    }
                    .size(enemySizeDp)
                    .border(2.dp, Color(0xFFFACC15).copy(alpha = 0.9f), RoundedCornerShape(10.dp))
                    .background(Color.Black.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
                    .pointerInput(Unit) {
                        detectDragGestures { change, drag ->
                            change.consume()
                            layout = layout.copy(
                                enemyX = (layout.enemyX + drag.x / stageW).coerceIn(0.06f, 0.94f),
                                enemyY = (layout.enemyY + drag.y / stageH).coerceIn(0.08f, 0.74f)
                            )
                        }
                    }
                    .testTag("drag_enemy_sprite"),
                contentAlignment = Alignment.Center
            ) {
                CreatureSpriteView(creature = sampleEnemy, preferBack = false, modifier = Modifier.fillMaxSize().padding(4.dp))
                DragBadge("RIVAL", Modifier.align(Alignment.TopStart))
            }

            // 2. Draggable Player Sprite
            val playerSizeDp = (132f * layout.playerScale).dp
            val playerSizePx = with(density) { playerSizeDp.toPx() }
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (layout.playerX * stageW - playerSizePx / 2f).roundToInt(),
                            (layout.playerY * stageH - playerSizePx / 2f).roundToInt()
                        )
                    }
                    .size(playerSizeDp)
                    .border(2.dp, Color(0xFF34D399).copy(alpha = 0.9f), RoundedCornerShape(10.dp))
                    .background(Color.Black.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
                    .pointerInput(Unit) {
                        detectDragGestures { change, drag ->
                            change.consume()
                            layout = layout.copy(
                                playerX = (layout.playerX + drag.x / stageW).coerceIn(0.06f, 0.94f),
                                playerY = (layout.playerY + drag.y / stageH).coerceIn(0.08f, 0.74f)
                            )
                        }
                    }
                    .testTag("drag_player_sprite"),
                contentAlignment = Alignment.Center
            ) {
                CreatureSpriteView(creature = samplePlayer, preferBack = true, modifier = Modifier.fillMaxSize().padding(4.dp))
                DragBadge("ALIADO", Modifier.align(Alignment.TopStart))
            }

            // 3. Draggable Enemy HP Plate
            val eHudW = 210.dp
            val eHudH = 58.dp
            val eHudWPx = with(density) { eHudW.toPx() }
            val eHudHPx = with(density) { eHudH.toPx() }
            DraggablePreviewPlate(
                label = "PS RIVAL",
                borderColor = Color(0xFFFACC15),
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (layout.enemyHudX * stageW - eHudWPx / 2f).roundToInt(),
                            (layout.enemyHudY * stageH - eHudHPx / 2f).roundToInt()
                        )
                    }
                    .size(eHudW, eHudH)
                    .pointerInput(Unit) {
                        detectDragGestures { change, drag ->
                            change.consume()
                            layout = layout.copy(
                                enemyHudX = (layout.enemyHudX + drag.x / stageW).coerceIn(0.10f, 0.90f),
                                enemyHudY = (layout.enemyHudY + drag.y / stageH).coerceIn(0.08f, 0.72f)
                            )
                        }
                    }
            )

            // 4. Draggable Player HP Plate
            DraggablePreviewPlate(
                label = "PS ALIADO",
                borderColor = Color(0xFF34D399),
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (layout.playerHudX * stageW - eHudWPx / 2f).roundToInt(),
                            (layout.playerHudY * stageH - eHudHPx / 2f).roundToInt()
                        )
                    }
                    .size(eHudW, eHudH)
                    .pointerInput(Unit) {
                        detectDragGestures { change, drag ->
                            change.consume()
                            layout = layout.copy(
                                playerHudX = (layout.playerHudX + drag.x / stageW).coerceIn(0.10f, 0.90f),
                                playerHudY = (layout.playerHudY + drag.y / stageH).coerceIn(0.08f, 0.72f)
                            )
                        }
                    }
            )
        }

        // Compact floating Top Bar
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color(0xFF0E1D17).copy(alpha = 0.88f),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Volver", tint = Color.White)
                }
                FilterChip(
                    selected = editScope == StageScope.MAP,
                    onClick = { editScope = StageScope.MAP },
                    label = { Text("Mapa: ${map.name}", maxLines = 1) }
                )
                FilterChip(
                    selected = editScope == StageScope.THEME,
                    onClick = { editScope = StageScope.THEME },
                    label = { Text("Bioma: ${map.displayThemeLabel()}", maxLines = 1) }
                )
                FilterChip(
                    selected = showPanel,
                    onClick = { showPanel = !showPanel },
                    leadingIcon = { Icon(Icons.Rounded.Tune, null, Modifier.size(16.dp)) },
                    label = { Text("Fondo y tamaños") }
                )
                Spacer(Modifier.width(4.dp))
                Button(
                    onClick = {
                        if (editScope == StageScope.MAP) onSaveMapLayout(layout)
                        else onSaveThemeLayout(map.theme, layout)
                    },
                    modifier = Modifier.testTag("save_battle_stage_button")
                ) {
                    Icon(Icons.Rounded.Save, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Guardar")
                }
            }
        }

        // Collapsible Background & Scale panel
        if (showPanel) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                tonalElevation = 8.dp,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(end = 12.dp, top = 56.dp, bottom = 12.dp)
                    .width(270.dp)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "Arrastra cada caja en la arena",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.PhotoLibrary, null, Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Galería", fontSize = 11.sp)
                        }
                        OutlinedButton(
                            onClick = { filePicker.launch(arrayOf("image/*")) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.FolderOpen, null, Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Archivos", fontSize = 11.sp)
                        }
                    }
                    if (hasOwnBg) {
                        OutlinedButton(
                            onClick = { onResetBgAsset(activeBgAssetId, activeBgLabel) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.RestartAlt, null, Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Restaurar fondo", fontSize = 11.sp)
                        }
                    }
                    Column {
                        Text("Tamaño Rival: ${(layout.enemyScale * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
                        Slider(
                            value = layout.enemyScale,
                            onValueChange = { layout = layout.copy(enemyScale = it) },
                            valueRange = 0.5f..2.2f
                        )
                    }
                    Column {
                        Text("Tamaño Aliado: ${(layout.playerScale * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
                        Slider(
                            value = layout.playerScale,
                            onValueChange = { layout = layout.copy(playerScale = it) },
                            valueRange = 0.5f..2.2f
                        )
                    }
                    OutlinedButton(
                        onClick = { layout = BattleLayout() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Restaurar posiciones", fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun DragBadge(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .padding(3.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(Color.Black.copy(alpha = 0.72f))
            .padding(horizontal = 5.dp, vertical = 2.dp)
    ) {
        Text(text, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun DraggablePreviewPlate(
    label: String,
    borderColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = DialogCream.copy(alpha = 0.94f),
        modifier = modifier.border(2.5.dp, borderColor, RoundedCornerShape(10.dp))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "$label · Arrastrar",
                fontFamily = PixelDisplayFont,
                fontSize = 7.sp,
                color = DialogInk
            )
            Spacer(Modifier.height(5.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(DialogBorderDark)
                    .padding(1.5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.75f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(3.dp))
                        .background(HpGreen)
                )
            }
        }
    }
}

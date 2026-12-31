package com.example.ui

import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropUp
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ExitToApp
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.findActivity
import com.example.engine.CreatureSpriteView
import com.example.engine.drawCharacterSprite
import com.example.engine.drawFollowCreature
import com.example.engine.drawPixelTileById
import com.example.engine.drawSignpost
import com.example.model.Facing
import com.example.model.MapTheme
import com.example.model.SpriteAssetSlots
import com.example.model.SpriteCodec
import com.example.model.parseHexColor
import com.example.ui.theme.DialogBorderDark
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.MonoDataFont
import com.example.ui.theme.PixelDisplayFont
import com.example.viewmodel.GameEngineViewModel
import kotlinx.coroutines.delay

@Composable
fun GamePlayerScreen(
    engineVm: GameEngineViewModel,
    onExit: () -> Unit
) {
    BackHandler(onBack = onExit)

    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }

    // Automatically switch to LANDSCAPE for authentic horizontal touch play
    DisposableEffect(activity) {
        val previous = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        onDispose {
            activity?.requestedOrientation = previous
        }
    }

    val session by engineVm.state.collectAsStateWithLifecycle()
    val haptics = LocalHapticFeedback.current

    // Decode any custom user-edited tile, player, and NPC sprites once per asset change
    val customBitmaps = remember(session.customAssets) {
        session.customAssets.mapValues { (_, b64) -> SpriteCodec.decodeBase64ToImageBitmap(b64) }
    }

    // Gentle animated water ripples & tall-grass breeze
    var animTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(560)
            animTick = (animTick + 1) % 4
        }
    }

    // Auto-clear brief toast banner
    LaunchedEffect(session.toast) {
        if (session.toast != null) {
            delay(2200)
            engineVm.clearToast()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A1410))
    ) {
        val activeBattle = session.battle
        if (activeBattle != null) {
            BattleOverlay(
                battle = activeBattle,
                party = session.party,
                creatures = session.creatures,
                customAssets = session.customAssets,
                currentMap = session.currentMap,
                themeBattleLayouts = session.projectThemeBattleLayouts,
                potions = session.potions,
                spheres = session.spheres,
                onSelectMenu = { engineVm.setBattleMenu(it) },
                onUseMove = { move, idx -> engineVm.useMove(move, idx) },
                onUsePotion = { engineVm.usePotion() },
                onThrowSphere = { engineVm.throwSphere() },
                onSwitchCreature = { engineVm.switchCreature(it) },
                onFlee = { engineVm.flee() }
            )
        } else {
            // Overworld Pixel Art Camera Canvas
            val map = session.currentMap
            if (map != null) {
                val tiles = remember(map.id, map.tilesCsv) { map.tileArray() }
                val theme = remember(map.theme) { MapTheme.fromKey(map.theme) }
                val customGroundColor = remember(theme, map.customGroundHex) {
                    if (theme == MapTheme.CUSTOM) parseHexColor(map.customGroundHex, Color(0xFF6D28D9)) else null
                }
                val portalSet = remember(map.portals) { map.portals.map { it.fromX to it.fromY }.toSet() }
                val mapTrainers = remember(session.trainers, map.id) {
                    session.trainers.filter { it.mapId == map.id }
                }

                val followCreature = session.activePartyMember?.let { session.creatures[it.creatureId] }
                val followBmpBase = remember(followCreature?.followSpriteBase64, followCreature?.frontSpriteBase64) {
                    val b64 = followCreature?.followSpriteBase64?.takeIf { it.isNotBlank() }
                        ?: followCreature?.frontSpriteBase64
                    SpriteCodec.decodeBase64ToImageBitmap(b64)
                }
                val followBmpStep = remember(followCreature?.followWalkSpriteBase64) {
                    SpriteCodec.decodeBase64ToImageBitmap(followCreature?.followWalkSpriteBase64)
                }

                BoxWithConstraints(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val visibleTilesY = 9f
                        val tilePx = size.height / visibleTilesY
                        val camCenterX = (session.playerX + 0.5f) * tilePx
                        val camCenterY = (session.playerY + 0.5f) * tilePx
                        val originX = size.width / 2f - camCenterX
                        val originY = size.height / 2f - camCenterY

                        for (y in 0 until map.height) {
                            for (x in 0 until map.width) {
                                val left = originX + x * tilePx
                                val top = originY + y * tilePx
                                if (left + tilePx < 0 || left > size.width || top + tilePx < 0 || top > size.height) continue
                                val rawTileId = if (x in 0 until map.width && y in 0 until map.height) {
                                    tiles[y * map.width + x]
                                } else 4
                                drawPixelTileById(
                                    tileId = rawTileId,
                                    theme = theme,
                                    left = left,
                                    top = top,
                                    tileSize = tilePx,
                                    isPortal = portalSet.contains(x to y),
                                    animTick = animTick,
                                    customBitmaps = customBitmaps,
                                    customGroundColor = customGroundColor
                                )
                            }
                        }

                        // Draw interactive signposts
                        map.signposts.forEach { sp ->
                            if (sp.x in 0 until map.width && sp.y in 0 until map.height) {
                                drawSignpost(originX + sp.x * tilePx, originY + sp.y * tilePx, tilePx)
                            }
                        }

                        // Draw NPCs / Trainers
                        mapTrainers.forEach { tr ->
                            drawCharacterSprite(
                                left = originX + tr.posX * tilePx,
                                top = originY + tr.posY * tilePx,
                                tileSize = tilePx,
                                facing = Facing.fromKey(tr.facing),
                                styleId = tr.spriteStyle,
                                isDefeated = session.defeatedTrainerIds.contains(tr.id),
                                customBitmap = customBitmaps[SpriteAssetSlots.npcAssetId(tr.spriteStyle)]
                            )
                        }

                        // Draw following companion creature one tile behind the player
                        if (session.followEnabled && followCreature != null &&
                            (session.prevPlayerX != session.playerX || session.prevPlayerY != session.playerY)
                        ) {
                            val activeFollowBmp = if (session.stepPhase == 1 && followBmpStep != null) followBmpStep else followBmpBase
                            val followBob = if ((animTick + session.stepPhase) % 2 == 0) 0f else -tilePx * 0.06f
                            drawFollowCreature(
                                left = originX + session.prevPlayerX * tilePx,
                                top = originY + session.prevPlayerY * tilePx,
                                tileSize = tilePx,
                                creature = followCreature,
                                customBitmap = activeFollowBmp,
                                bobOffset = followBob,
                                isShiny = session.activePartyMember?.isShiny == true
                            )
                        }

                        // Draw protagonist sprite with 3-frame walk animation cycle
                        val bob = if (session.stepPhase == 0) 0f else -tilePx * 0.08f
                        val walkFrameBmp = when (session.stepCount % 3) {
                            1 -> customBitmaps[SpriteAssetSlots.PLAYER_WALK_1_ID] ?: customBitmaps[SpriteAssetSlots.PLAYER_ASSET_ID]
                            2 -> customBitmaps[SpriteAssetSlots.PLAYER_WALK_2_ID] ?: customBitmaps[SpriteAssetSlots.PLAYER_ASSET_ID]
                            else -> customBitmaps[SpriteAssetSlots.PLAYER_ASSET_ID]
                        }
                        drawCharacterSprite(
                            left = originX + session.playerX * tilePx,
                            top = originY + session.playerY * tilePx,
                            tileSize = tilePx,
                            facing = session.facing,
                            styleId = 0,
                            bobOffset = bob,
                            stepPhase = session.stepPhase,
                            customBitmap = walkFrameBmp
                        )
                    }
                }
            }

            // Retro Semi-transparent Top HUD Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFF14241E).copy(alpha = 0.78f),
                    modifier = Modifier.border(1.5.dp, Color(0xFF6BC4AD).copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                ) {
                    Text(
                        text = "${session.currentMap?.name ?: "Mapa"}  ${session.playerX},${session.playerY}",
                        fontFamily = PixelDisplayFont,
                        fontSize = 8.sp,
                        color = Color(0xFFFBF8EC),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFF14241E).copy(alpha = 0.80f),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .border(1.5.dp, Color(0xFF6BC4AD).copy(alpha = 0.75f), RoundedCornerShape(8.dp))
                        .clickable { engineVm.toggleMenu() }
                        .testTag("game_menu_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Menu, contentDescription = "Menú", tint = Color(0xFFFBF8EC), modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("MENÚ", fontFamily = PixelDisplayFont, fontSize = 8.sp, color = Color(0xFFFBF8EC))
                    }
                }
            }

            // Authentic Translucent GBA-Style Touch Controls (Beveled D-Pad + Circular A/B)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                // Beveled D-pad Cross bottom-left
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .size(156.dp),
                    contentAlignment = Alignment.Center
                ) {
                    // Subtle center pivot disc so it reads as one solid handheld D-pad
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF1B2420).copy(alpha = 0.56f))
                            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(8.dp))
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .align(Alignment.Center)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.35f))
                                .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
                        )
                    }

                    DPadButton(
                        rotationDeg = 0f,
                        contentDescription = "Arriba",
                        isUpDown = true,
                        modifier = Modifier.align(Alignment.TopCenter)
                    ) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        engineVm.step(Facing.UP)
                    }
                    DPadButton(
                        rotationDeg = 180f,
                        contentDescription = "Abajo",
                        isUpDown = true,
                        modifier = Modifier.align(Alignment.BottomCenter)
                    ) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        engineVm.step(Facing.DOWN)
                    }
                    DPadButton(
                        rotationDeg = 90f,
                        contentDescription = "Izquierda",
                        isUpDown = false,
                        modifier = Modifier.align(Alignment.CenterStart)
                    ) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        engineVm.step(Facing.LEFT)
                    }
                    DPadButton(
                        rotationDeg = -90f,
                        contentDescription = "Derecha",
                        isUpDown = false,
                        modifier = Modifier.align(Alignment.CenterEnd)
                    ) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        engineVm.step(Facing.RIGHT)
                    }
                }

                // Classic beveled A / B Action Buttons bottom-right
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ActionRoundButton(
                        label = "B",
                        topColor = Color(0xFF475569).copy(alpha = 0.80f),
                        bottomColor = Color(0xFF1E293B).copy(alpha = 0.82f),
                        ringColor = Color(0xFFCBD5E1).copy(alpha = 0.55f),
                        modifier = Modifier.testTag("game_btn_b")
                    ) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        engineVm.pressB()
                    }
                    ActionRoundButton(
                        label = "A",
                        topColor = Color(0xFF10B981).copy(alpha = 0.86f),
                        bottomColor = Color(0xFF047857).copy(alpha = 0.88f),
                        ringColor = Color(0xFFA7F3D0).copy(alpha = 0.7f),
                        modifier = Modifier
                            .padding(bottom = 26.dp)
                            .testTag("game_btn_a")
                    ) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        engineVm.pressA()
                    }
                }
            }

            // Active NPC Double-Framed Emerald Pixel Dialog Box
            if (session.activeDialog.isNotEmpty()) {
                val infinite = rememberInfiniteTransition(label = "npcArrow")
                val arrowAlpha by infinite.animateFloat(
                    initialValue = 1f,
                    targetValue = 0.25f,
                    animationSpec = infiniteRepeatable(tween(520), RepeatMode.Reverse),
                    label = "npcArrowBlink"
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(horizontal = 176.dp, vertical = 14.dp)
                        .fillMaxWidth()
                        .shadow(6.dp, RoundedCornerShape(10.dp))
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF1F3832))
                        .border(2.5.dp, DialogBorderDark, RoundedCornerShape(10.dp))
                        .padding(4.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(Color(0xFF2E5C50))
                        .border(1.5.dp, Color(0xFF6BC4AD), RoundedCornerShape(7.dp))
                        .clickable { engineVm.pressA() }
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = session.activeDialog.first(),
                            fontFamily = PixelDisplayFont,
                            fontSize = 10.sp,
                            lineHeight = 18.sp,
                            color = Color(0xFFFBF8EC),
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "▼",
                            fontFamily = PixelDisplayFont,
                            fontSize = 10.sp,
                            color = Color(0xFFFACC15),
                            modifier = Modifier.alpha(arrowAlpha)
                        )
                    }
                }
            }

            // In-game Pause / Save / Team Menu Overlay
            if (session.menuOpen) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.48f))
                        .clickable { engineVm.toggleMenu() },
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .width(340.dp)
                            .border(2.5.dp, Color(0xFF6BC4AD).copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                            .clickable(enabled = false) {}
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "MENÚ DE JUEGO",
                                fontFamily = PixelDisplayFont,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                "Medallas: ${session.badges} · Pociones: ${session.potions} · Esferas: ${session.spheres}",
                                fontFamily = MonoDataFont,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (session.partyViewerOpen) {
                                session.party.forEach { member ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        val cr = session.creatures[member.creatureId]
                                        CreatureSpriteView(
                                            creature = cr,
                                            isShiny = member.isShiny,
                                            shinyBase64Override = cr?.let { session.customAssets[SpriteAssetSlots.shinyFrontAssetId(it.id)] },
                                            modifier = Modifier.size(38.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${member.nickname}${if (member.isShiny) " ✨" else ""} Nv.${member.level}", style = MaterialTheme.typography.labelLarge)
                                            Text("PS ${member.currentHp}/${member.maxHp}", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            } else {
                                OutlinedButton(
                                    onClick = { engineVm.togglePartyViewer() },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Rounded.Pets, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Ver equipo (${session.party.size})")
                                }
                                OutlinedButton(
                                    onClick = { engineVm.toggleFollowCreature() },
                                    modifier = Modifier.fillMaxWidth().testTag("toggle_follow_button")
                                ) {
                                    Text(if (session.followEnabled) "Criatura te sigue: SÍ" else "Criatura te sigue: NO")
                                }
                            }
                            Button(
                                onClick = {
                                    engineVm.saveToCloud()
                                    engineVm.toggleMenu()
                                },
                                enabled = !session.isSaving,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("save_cloud_game_button")
                            ) {
                                Icon(Icons.Rounded.CloudUpload, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(if (session.isSaving) "Guardando..." else "Guardar en la nube")
                            }
                            OutlinedButton(
                                onClick = onExit,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.ExitToApp, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Salir al editor")
                            }
                        }
                    }
                }
            }
        }

        // Transient Toast Badge
        session.toast?.let { msg ->
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = EmeraldPrimary.copy(alpha = 0.94f),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(top = 10.dp)
                    .border(2.dp, Color(0xFF064E3B), RoundedCornerShape(10.dp))
            ) {
                Text(
                    text = msg,
                    color = Color(0xFF022C22),
                    fontFamily = PixelDisplayFont,
                    fontSize = 8.sp,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun DPadButton(
    rotationDeg: Float,
    contentDescription: String,
    isUpDown: Boolean,
    modifier: Modifier = Modifier,
    onStep: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    // Continuous hold-to-walk for silky retro exploration
    LaunchedEffect(pressed) {
        if (pressed) {
            onStep()
            delay(250)
            while (true) {
                onStep()
                delay(160)
            }
        }
    }

    Box(
        modifier = modifier
            .size(52.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(
                Brush.verticalGradient(
                    colors = if (pressed) {
                        listOf(Color(0xFF10B981).copy(alpha = 0.85f), Color(0xFF065F46).copy(alpha = 0.88f))
                    } else {
                        listOf(Color(0xFF33413B).copy(alpha = 0.68f), Color(0xFF161E1A).copy(alpha = 0.72f))
                    }
                )
            )
            .border(
                width = 1.5.dp,
                color = if (pressed) Color(0xFFA7F3D0).copy(alpha = 0.8f) else Color.White.copy(alpha = 0.28f),
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(interactionSource = interaction, indication = null, onClick = {}),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (isUpDown) Icons.Rounded.ArrowDropUp else Icons.Rounded.PlayArrow,
            contentDescription = contentDescription,
            tint = Color.White.copy(alpha = if (pressed) 1f else 0.86f),
            modifier = Modifier
                .size(28.dp)
                .rotate(if (isUpDown) rotationDeg else if (rotationDeg > 0) 180f else 0f)
        )
    }
}

@Composable
private fun ActionRoundButton(
    label: String,
    topColor: Color,
    bottomColor: Color,
    ringColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .size(60.dp)
            .shadow(4.dp, CircleShape)
            .clip(CircleShape)
            .background(Brush.verticalGradient(listOf(topColor, bottomColor)))
            .border(2.dp, ringColor, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontFamily = PixelDisplayFont,
            fontSize = 14.sp,
            color = Color.White
        )
    }
}

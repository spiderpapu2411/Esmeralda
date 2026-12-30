package com.example.ui

import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.rounded.ArrowDropDown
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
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
import com.example.engine.drawPixelTile
import com.example.model.Facing
import com.example.model.MapTheme
import com.example.ui.theme.BattleRed
import com.example.ui.theme.DialogBorderAccent
import com.example.ui.theme.DialogBorderDark
import com.example.ui.theme.DialogCream
import com.example.ui.theme.DialogInk
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.MonoDataFont
import com.example.ui.theme.PixelDisplayFont
import com.example.ui.theme.WaterBlue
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
                potions = session.potions,
                spheres = session.spheres,
                onSelectMenu = { engineVm.setBattleMenu(it) },
                onUseMove = { engineVm.useMove(it) },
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
                val portalSet = remember(map.portals) { map.portals.map { it.fromX to it.fromY }.toSet() }
                val mapTrainers = remember(session.trainers, map.id) {
                    session.trainers.filter { it.mapId == map.id }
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
                                drawPixelTile(
                                    tile = map.tileAt(x, y, tiles),
                                    theme = theme,
                                    left = left,
                                    top = top,
                                    tileSize = tilePx,
                                    isPortal = portalSet.contains(x to y)
                                )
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
                                isDefeated = session.defeatedTrainerIds.contains(tr.id)
                            )
                        }

                        // Draw player sprite with subtle step bounce
                        val bob = if (session.stepPhase == 0) 0f else -tilePx * 0.08f
                        drawCharacterSprite(
                            left = originX + session.playerX * tilePx,
                            top = originY + session.playerY * tilePx,
                            tileSize = tilePx,
                            facing = session.facing,
                            styleId = 0,
                            bobOffset = bob
                        )
                    }
                }
            }

            // Semi-transparent Top HUD Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color.Black.copy(alpha = 0.52f)
                ) {
                    Text(
                        text = "${session.currentMap?.name ?: "Mapa"}  (${session.playerX},${session.playerY})",
                        fontFamily = MonoDataFont,
                        fontSize = 11.sp,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color.Black.copy(alpha = 0.56f),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { engineVm.toggleMenu() }
                        .testTag("game_menu_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Menu, contentDescription = "Menú", tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Menú", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            // Semi-transparent Touch Controls Overlay (D-Pad Left + A/B Right)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 18.dp, vertical = 14.dp)
            ) {
                // D-pad bottom-left
                Column(
                    modifier = Modifier.align(Alignment.BottomStart),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    DPadButton(
                        rotationDeg = 0f,
                        contentDescription = "Arriba",
                        isUpDown = true
                    ) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        engineVm.step(Facing.UP)
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(42.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        DPadButton(
                            rotationDeg = 90f,
                            contentDescription = "Izquierda",
                            isUpDown = false
                        ) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            engineVm.step(Facing.LEFT)
                        }
                        DPadButton(
                            rotationDeg = -90f,
                            contentDescription = "Derecha",
                            isUpDown = false
                        ) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            engineVm.step(Facing.RIGHT)
                        }
                    }
                    DPadButton(
                        rotationDeg = 180f,
                        contentDescription = "Abajo",
                        isUpDown = true
                    ) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        engineVm.step(Facing.DOWN)
                    }
                }

                // Action buttons A / B bottom-right
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ActionRoundButton(
                        label = "B",
                        color = WaterBlue.copy(alpha = 0.72f),
                        modifier = Modifier.testTag("game_btn_b")
                    ) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        engineVm.pressB()
                    }
                    ActionRoundButton(
                        label = "A",
                        color = BattleRed.copy(alpha = 0.78f),
                        modifier = Modifier
                            .padding(bottom = 26.dp)
                            .testTag("game_btn_a")
                    ) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        engineVm.pressA()
                    }
                }
            }

            // Active NPC Dialog Box
            if (session.activeDialog.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = DialogCream,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(horizontal = 160.dp, vertical = 14.dp)
                        .fillMaxWidth()
                        .border(3.dp, DialogBorderDark, RoundedCornerShape(12.dp))
                        .padding(2.dp)
                        .border(1.5.dp, DialogBorderAccent, RoundedCornerShape(10.dp))
                        .clickable { engineVm.pressA() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = session.activeDialog.first(),
                            color = DialogInk,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Rounded.ArrowDropDown,
                            contentDescription = "Continuar",
                            tint = DialogBorderAccent,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            }

            // In-game Pause / Save / Team Menu Overlay
            if (session.menuOpen) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.45f))
                        .clickable { engineVm.toggleMenu() },
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .width(340.dp)
                            .clickable(enabled = false) {}
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "MENÚ DE JUEGO",
                                fontFamily = PixelDisplayFont,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                "Medallas: ${session.badges} · Pociones: ${session.potions} · Esferas: ${session.spheres}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (session.partyViewerOpen) {
                                session.party.forEach { member ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        CreatureSpriteView(
                                            creature = session.creatures[member.creatureId],
                                            modifier = Modifier.size(38.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${member.nickname} Nv.${member.level}", style = MaterialTheme.typography.labelLarge)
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
                shape = RoundedCornerShape(12.dp),
                color = EmeraldPrimary.copy(alpha = 0.92f),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(top = 10.dp)
            ) {
                Text(
                    text = msg,
                    color = Color(0xFF022C22),
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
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
    onStep: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    // Continuous hold-to-walk for silky retro exploration
    LaunchedEffect(pressed) {
        if (pressed) {
            onStep()
            delay(260)
            while (true) {
                onStep()
                delay(165)
            }
        }
    }

    Box(
        modifier = Modifier
            .size(50.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.Black.copy(alpha = if (pressed) 0.65f else 0.38f))
            .border(1.5.dp, Color.White.copy(alpha = 0.32f), RoundedCornerShape(12.dp))
            .clickable(interactionSource = interaction, indication = null, onClick = {}),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (isUpDown) Icons.Rounded.ArrowDropUp else Icons.Rounded.PlayArrow,
            contentDescription = contentDescription,
            tint = Color.White.copy(alpha = 0.92f),
            modifier = Modifier
                .size(28.dp)
                .rotate(if (isUpDown) rotationDeg else if (rotationDeg > 0) 180f else 0f)
        )
    }
}

@Composable
private fun ActionRoundButton(
    label: String,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .size(58.dp)
            .clip(CircleShape)
            .background(color)
            .border(2.dp, Color.White.copy(alpha = 0.5f), CircleShape)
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

package com.example.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import kotlin.math.sin
import coil.compose.AsyncImage
import com.example.R
import com.example.engine.CreatureSpriteView
import com.example.engine.drawCharacterSprite
import com.example.model.BattleLayout
import com.example.model.Creature
import com.example.model.ElementType
import com.example.model.Facing
import com.example.model.GameMap
import com.example.model.MoveData
import com.example.model.PartyMember
import com.example.model.SpriteAssetSlots
import com.example.model.SpriteCodec
import com.example.ui.theme.BattleRed
import com.example.ui.theme.DialogBorderAccent
import com.example.ui.theme.DialogBorderDark
import com.example.ui.theme.DialogCream
import com.example.ui.theme.DialogInk
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.HpGreen
import com.example.ui.theme.HpRed
import com.example.ui.theme.HpYellow
import com.example.ui.theme.MonoDataFont
import com.example.ui.theme.PixelDisplayFont
import com.example.ui.theme.UiBodyFont
import com.example.ui.theme.WaterBlue
import com.example.ui.theme.XpBlue
import com.example.viewmodel.BattleMenuMode
import com.example.viewmodel.BattleState

@Composable
fun BattleOverlay(
    battle: BattleState,
    party: List<PartyMember>,
    creatures: Map<String, Creature>,
    customAssets: Map<String, String> = emptyMap(),
    currentMap: GameMap? = null,
    themeBattleLayouts: Map<String, Map<String, Any>>? = null,
    potions: Int,
    spheres: Int,
    onSelectMenu: (BattleMenuMode) -> Unit,
    onUseMove: (MoveData, Int) -> Unit,
    onUsePotion: () -> Unit,
    onThrowSphere: () -> Unit,
    onSwitchCreature: (Int) -> Unit,
    onFlee: () -> Unit
) {
    val enemyPair = battle.currentEnemy
    val enemyCreature = enemyPair?.first
    val enemyLevel = enemyPair?.second ?: 1
    val playerMember = party.getOrNull(battle.playerIndex)
    val playerCreature = playerMember?.let { creatures[it.creatureId] }

    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_battle_bg_meadow)
    } else null

    val infinite = rememberInfiniteTransition(label = "battleArrow")
    val arrowAlpha by infinite.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(tween(520), RepeatMode.Reverse),
        label = "arrowBlink"
    )

    // Pre-battle trainer throw-sphere 3-frame intro animation
    val introKey = "${battle.isWild}_${battle.trainer?.id.orEmpty()}"
    var showThrowIntro by remember(introKey) { mutableStateOf(true) }
    var throwFrame by remember(introKey) { mutableIntStateOf(0) }
    val tossProgress = remember(introKey) { Animatable(0f) }
    val throwFrames = remember(customAssets) {
        listOf(
            SpriteCodec.decodeBase64ToImageBitmap(customAssets[SpriteAssetSlots.PLAYER_THROW_1_ID] ?: customAssets[SpriteAssetSlots.PLAYER_ASSET_ID]),
            SpriteCodec.decodeBase64ToImageBitmap(customAssets[SpriteAssetSlots.PLAYER_THROW_2_ID] ?: customAssets[SpriteAssetSlots.PLAYER_THROW_1_ID] ?: customAssets[SpriteAssetSlots.PLAYER_ASSET_ID]),
            SpriteCodec.decodeBase64ToImageBitmap(customAssets[SpriteAssetSlots.PLAYER_THROW_3_ID] ?: customAssets[SpriteAssetSlots.PLAYER_THROW_2_ID] ?: customAssets[SpriteAssetSlots.PLAYER_ASSET_ID])
        )
    }

    LaunchedEffect(introKey) {
        throwFrame = 0
        delay(260)
        throwFrame = 1
        delay(240)
        throwFrame = 2
        tossProgress.animateTo(1f, animationSpec = tween(520))
        delay(220)
        showThrowIntro = false
    }

    val density = LocalDensity.current
    val resolvedLayout = remember(currentMap?.id, currentMap?.battleLayout, themeBattleLayouts) {
        currentMap?.resolvedBattleLayout(themeBattleLayouts) ?: BattleLayout()
    }
    val customBgBase64 = remember(currentMap?.id, currentMap?.theme, customAssets) {
        if (currentMap != null) {
            customAssets[SpriteAssetSlots.battleBgMapAssetId(currentMap.id)]
                ?: customAssets[SpriteAssetSlots.battleBgThemeAssetId(currentMap.theme)]
        } else null
    }
    val customBgBitmap = remember(customBgBase64) {
        SpriteCodec.decodeBase64ToImageBitmap(customBgBase64)
    }
    val enemyShinyOverride = if (battle.enemyIsShiny && enemyCreature != null) {
        customAssets[SpriteAssetSlots.shinyFrontAssetId(enemyCreature.id)]
    } else null
    val playerIsShiny = playerMember?.isShiny == true
    val playerShinyOverride = if (playerIsShiny && playerCreature != null) {
        customAssets[SpriteAssetSlots.shinyBackAssetId(playerCreature.id)]
            ?: customAssets[SpriteAssetSlots.shinyFrontAssetId(playerCreature.id)]
    } else null

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val stageW = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val stageH = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)

        // Custom per-map / per-biome battle background or classic emerald meadow fallback
        if (customBgBitmap != null) {
            Image(
                bitmap = customBgBitmap,
                contentDescription = "Arena de batalla personalizada",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            AsyncImage(
                model = R.drawable.img_battle_bg_meadow,
                contentDescription = "Arena de batalla pixel art",
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Positioned Enemy Sprite (driven by drag-and-drop BattleLayout)
        val enemySizeDp = (130f * resolvedLayout.enemyScale).dp
        val enemySizePx = with(density) { enemySizeDp.toPx() }
        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        (resolvedLayout.enemyX * stageW - enemySizePx / 2f).roundToInt(),
                        (resolvedLayout.enemyY * stageH - enemySizePx / 2f).roundToInt()
                    )
                }
                .size(enemySizeDp),
            contentAlignment = Alignment.Center
        ) {
            CreatureSpriteView(
                creature = enemyCreature,
                preferBack = false,
                isShiny = battle.enemyIsShiny,
                shinyBase64Override = enemyShinyOverride,
                modifier = Modifier.fillMaxSize()
            )
            if (battle.enemyIsShiny) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color(0xFFFACC15),
                    modifier = Modifier.align(Alignment.TopEnd)
                ) {
                    Text(
                        "✨ SHINY",
                        fontFamily = PixelDisplayFont,
                        fontSize = 6.sp,
                        color = Color(0xFF1F2937),
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }
            }
        }

        // Positioned Player Sprite
        val playerSizeDp = (136f * resolvedLayout.playerScale).dp
        val playerSizePx = with(density) { playerSizeDp.toPx() }
        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        (resolvedLayout.playerX * stageW - playerSizePx / 2f).roundToInt(),
                        (resolvedLayout.playerY * stageH - playerSizePx / 2f).roundToInt()
                    )
                }
                .size(playerSizeDp),
            contentAlignment = Alignment.Center
        ) {
            CreatureSpriteView(
                creature = playerCreature,
                preferBack = true,
                isShiny = playerIsShiny,
                shinyBase64Override = playerShinyOverride,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Positioned Enemy Status Plate
        val enemyPlateW = 248.dp
        val enemyPlateWPx = with(density) { enemyPlateW.toPx() }
        val plateHPx = with(density) { 68.dp.toPx() }
        StatusPlate(
            name = (enemyCreature?.name ?: "Rival") + if (battle.enemyIsShiny) " ✨" else "",
            level = enemyLevel,
            hp = battle.enemyHp,
            maxHp = battle.enemyMaxHp,
            xpRatio = null,
            subtitle = when {
                battle.enemyIsShiny -> "✨ SHINY · " + if (battle.isWild) "SALVAJE" else (battle.trainer?.name?.uppercase() ?: "RIVAL")
                battle.isWild -> "SALVAJE"
                else -> battle.trainer?.name?.uppercase() ?: "RIVAL"
            },
            isPlayer = false,
            modifier = Modifier
                .offset {
                    IntOffset(
                        (resolvedLayout.enemyHudX * stageW - enemyPlateWPx / 2f).roundToInt(),
                        (resolvedLayout.enemyHudY * stageH - plateHPx / 2f).roundToInt()
                    )
                }
                .width(enemyPlateW)
        )

        // Positioned Player Status Plate
        if (playerMember != null) {
            val xpNeeded = (playerMember.level * 20).coerceAtLeast(1)
            val pPlateW = 258.dp
            val pPlateWPx = with(density) { pPlateW.toPx() }
            StatusPlate(
                name = playerMember.nickname + if (playerIsShiny) " ✨" else "",
                level = playerMember.level,
                hp = playerMember.currentHp,
                maxHp = playerMember.maxHp,
                xpRatio = (playerMember.xp.toFloat() / xpNeeded).coerceIn(0f, 1f),
                subtitle = if (playerIsShiny) "✨ SHINY" else null,
                isPlayer = true,
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (resolvedLayout.playerHudX * stageW - pPlateWPx / 2f).roundToInt(),
                            (resolvedLayout.playerHudY * stageH - plateHPx / 2f).roundToInt()
                        )
                    }
                    .width(pPlateW)
            )
        }

        // Bottom Row: Classic Emerald Double-Framed Pixel Dialog Box + 2x2 Retro Command Menu
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(108.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Classic GBA Emerald double-bordered dialog panel
                Box(
                    modifier = Modifier
                        .weight(1.18f)
                        .fillMaxHeight()
                        .shadow(4.dp, RoundedCornerShape(10.dp))
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF1F3832))
                        .border(2.5.dp, DialogBorderDark, RoundedCornerShape(10.dp))
                        .padding(4.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(Color(0xFF2E5C50))
                        .border(1.5.dp, Color(0xFF6BC4AD), RoundedCornerShape(7.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = battle.message,
                        fontFamily = PixelDisplayFont,
                        fontSize = 10.sp,
                        lineHeight = 18.sp,
                        color = Color(0xFFFBF8EC),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(end = 18.dp)
                    )
                    if (!battle.locked) {
                        Text(
                            text = "▼",
                            fontFamily = PixelDisplayFont,
                            fontSize = 10.sp,
                            color = Color(0xFFFACC15),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .alpha(arrowAlpha)
                        )
                    }
                }

                // Right Retro Command Menu
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .shadow(4.dp, RoundedCornerShape(10.dp))
                        .clip(RoundedCornerShape(10.dp))
                        .background(DialogBorderDark)
                        .padding(3.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(DialogCream)
                        .border(2.dp, DialogBorderAccent, RoundedCornerShape(8.dp))
                        .padding(5.dp)
                ) {
                    when (battle.menuMode) {
                        BattleMenuMode.MAIN -> Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                RetroMenuBtn("LUCHAR", BattleRed, Modifier.weight(1f), !battle.locked) {
                                    onSelectMenu(BattleMenuMode.MOVES)
                                }
                                RetroMenuBtn("EQUIPO", EmeraldPrimary, Modifier.weight(1f), !battle.locked) {
                                    onSelectMenu(BattleMenuMode.PARTY)
                                }
                            }
                            Row(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                RetroMenuBtn("MOCHILA", Color(0xFFD97706), Modifier.weight(1f), !battle.locked) {
                                    onSelectMenu(BattleMenuMode.BAG)
                                }
                                RetroMenuBtn("HUIR", WaterBlue, Modifier.weight(1f), !battle.locked) {
                                    onFlee()
                                }
                            }
                        }

                        BattleMenuMode.MOVES -> {
                            val moves = playerCreature?.moves.orEmpty().ifEmpty { listOf(MoveData()) }
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    moves.getOrNull(0)?.let { m ->
                                        val left = battle.remainingPp(battle.playerIndex, 0, m.pp.coerceIn(1, 99))
                                        RetroMenuBtn(m.name, ElementType.fromKey(m.elementType).color, Modifier.weight(1f), !battle.locked && left > 0, isCompact = true, subLabel = "POD ${m.power} · PP $left/${m.pp.coerceIn(1, 99)}") { onUseMove(m, 0) }
                                    }
                                    moves.getOrNull(1)?.let { m ->
                                        val left = battle.remainingPp(battle.playerIndex, 1, m.pp.coerceIn(1, 99))
                                        RetroMenuBtn(m.name, ElementType.fromKey(m.elementType).color, Modifier.weight(1f), !battle.locked && left > 0, isCompact = true, subLabel = "POD ${m.power} · PP $left/${m.pp.coerceIn(1, 99)}") { onUseMove(m, 1) }
                                    } ?: RetroMenuBtn("VOLVER", Color(0xFF64748B), Modifier.weight(1f), true, isCompact = true) { onSelectMenu(BattleMenuMode.MAIN) }
                                }
                                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    moves.getOrNull(2)?.let { m ->
                                        val left = battle.remainingPp(battle.playerIndex, 2, m.pp.coerceIn(1, 99))
                                        RetroMenuBtn(m.name, ElementType.fromKey(m.elementType).color, Modifier.weight(1f), !battle.locked && left > 0, isCompact = true, subLabel = "POD ${m.power} · PP $left/${m.pp.coerceIn(1, 99)}") { onUseMove(m, 2) }
                                    } ?: RetroMenuBtn("VOLVER", Color(0xFF64748B), Modifier.weight(1f), true, isCompact = true) { onSelectMenu(BattleMenuMode.MAIN) }
                                    moves.getOrNull(3)?.let { m ->
                                        val left = battle.remainingPp(battle.playerIndex, 3, m.pp.coerceIn(1, 99))
                                        RetroMenuBtn(m.name, ElementType.fromKey(m.elementType).color, Modifier.weight(1f), !battle.locked && left > 0, isCompact = true, subLabel = "POD ${m.power} · PP $left/${m.pp.coerceIn(1, 99)}") { onUseMove(m, 3) }
                                    } ?: RetroMenuBtn("ATRÁS", Color(0xFF475569), Modifier.weight(1f), true, isCompact = true) { onSelectMenu(BattleMenuMode.MAIN) }
                                }
                            }
                        }

                        BattleMenuMode.BAG -> Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                RetroMenuBtn("Poción x$potions", EmeraldPrimary, Modifier.weight(1f), potions > 0 && !battle.locked, isCompact = true) {
                                    onUsePotion()
                                }
                                RetroMenuBtn("Esfera x$spheres", BattleRed, Modifier.weight(1f), spheres > 0 && !battle.locked, isCompact = true) {
                                    onThrowSphere()
                                }
                            }
                            RetroMenuBtn("VOLVER", Color(0xFF475569), Modifier.fillMaxWidth().weight(0.75f), true, isCompact = true) {
                                onSelectMenu(BattleMenuMode.MAIN)
                            }
                        }

                        BattleMenuMode.PARTY -> Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                party.take(3).forEachIndexed { idx, m ->
                                    RetroMenuBtn(
                                        "${m.nickname.take(7)} ${m.currentHp}",
                                        if (idx == battle.playerIndex) Color(0xFF0F766E) else Color(0xFF334155),
                                        Modifier.weight(1f),
                                        m.currentHp > 0 && idx != battle.playerIndex,
                                        isCompact = true
                                    ) { onSwitchCreature(idx) }
                                }
                            }
                            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                party.drop(3).take(2).forEachIndexed { offset, m ->
                                    val idx = offset + 3
                                    RetroMenuBtn(
                                        "${m.nickname.take(7)} ${m.currentHp}",
                                        Color(0xFF334155),
                                        Modifier.weight(1f),
                                        m.currentHp > 0 && idx != battle.playerIndex,
                                        isCompact = true
                                    ) { onSwitchCreature(idx) }
                                }
                                RetroMenuBtn("VOLVER", Color(0xFF64748B), Modifier.weight(1f), true, isCompact = true) {
                                    onSelectMenu(BattleMenuMode.MAIN)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Authentic pre-battle trainer throw-sphere intro overlay (tap to skip)
        if (showThrowIntro) {
            val activeThrowBmp = throwFrames.getOrNull(throwFrame)
            val t = tossProgress.value
            val flashAlpha = if (t > 0.85f) ((t - 0.85f) / 0.15f).coerceIn(0f, 1f) * 0.72f else 0f
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.18f))
                    .clickable { showThrowIntro = false }
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                ) {
                    val trainerSide = minOf(size.height * 0.42f, 150.dp.toPx())
                    val slideOffset = (1f - t) * 28f
                    val tx = size.width * 0.12f - slideOffset
                    val ty = size.height * 0.36f

                    if (activeThrowBmp != null) {
                        drawImage(
                            image = activeThrowBmp,
                            dstOffset = IntOffset(tx.roundToInt(), ty.roundToInt()),
                            dstSize = IntSize(trainerSide.roundToInt(), trainerSide.roundToInt()),
                            filterQuality = FilterQuality.None
                        )
                    } else {
                        drawCharacterSprite(
                            left = tx,
                            top = ty,
                            tileSize = trainerSide,
                            facing = Facing.RIGHT,
                            styleId = 0,
                            bobOffset = if (throwFrame == 1) -12f else 0f,
                            stepPhase = throwFrame % 2
                        )
                    }

                    // Parabolic launched capture sphere on Frame 3
                    if (throwFrame == 2) {
                        val sx = tx + trainerSide * 0.72f + (size.width * 0.22f) * t
                        val sy = ty + trainerSide * 0.30f - sin(t * Math.PI).toFloat() * (size.height * 0.28f) + t * 50f
                        val r = 13.dp.toPx()
                        drawCircle(Color.White, radius = r, center = Offset(sx, sy))
                        drawArc(
                            color = BattleRed,
                            startAngle = 180f,
                            sweepAngle = 180f,
                            useCenter = true,
                            topLeft = Offset(sx - r, sy - r),
                            size = androidx.compose.ui.geometry.Size(r * 2, r * 2)
                        )
                        drawLine(Color(0xFF1E293B), Offset(sx - r, sy), Offset(sx + r, sy), strokeWidth = 3.dp.toPx())
                        drawCircle(Color(0xFF1E293B), radius = r, center = Offset(sx, sy), style = Stroke(width = 2.dp.toPx()))
                        drawCircle(Color.White, radius = r * 0.32f, center = Offset(sx, sy))
                        drawCircle(Color(0xFF1E293B), radius = r * 0.32f, center = Offset(sx, sy), style = Stroke(width = 1.8.dp.toPx()))
                    }

                    if (flashAlpha > 0f) {
                        drawRect(Color.White.copy(alpha = flashAlpha))
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusPlate(
    name: String,
    level: Int,
    hp: Int,
    maxHp: Int,
    xpRatio: Float?,
    subtitle: String?,
    isPlayer: Boolean,
    modifier: Modifier = Modifier
) {
    val hpFrac = (hp.toFloat() / maxHp.coerceAtLeast(1)).coerceIn(0f, 1f)
    val animatedHp by animateFloatAsState(targetValue = hpFrac, label = "hpBar")
    val barColor = when {
        animatedHp > 0.5f -> HpGreen
        animatedHp > 0.22f -> HpYellow
        else -> HpRed
    }
    val shape = RoundedCornerShape(
        topStart = if (isPlayer) 14.dp else 6.dp,
        topEnd = if (isPlayer) 6.dp else 14.dp,
        bottomStart = 6.dp,
        bottomEnd = 14.dp
    )

    Surface(
        shape = shape,
        color = DialogCream,
        shadowElevation = 5.dp,
        modifier = modifier
            .border(3.dp, DialogBorderDark, shape)
            .padding(2.dp)
            .border(1.dp, Color(0xFFD6CEB4), shape)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = name.uppercase(),
                    fontFamily = PixelDisplayFont,
                    fontSize = 9.sp,
                    color = DialogInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Nv$level",
                    fontFamily = PixelDisplayFont,
                    fontSize = 9.sp,
                    color = Color(0xFF0F766E)
                )
            }
            Spacer(Modifier.height(6.dp))
            // Classic GBA dark HP housing pill with "PS" badge
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF28342E))
                    .padding(horizontal = 5.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "PS",
                    fontFamily = PixelDisplayFont,
                    fontSize = 7.sp,
                    color = Color(0xFFFACC15)
                )
                Spacer(Modifier.width(5.dp))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xFF121A16))
                        .border(1.dp, Color(0xFF4C5C54), RoundedCornerShape(4.dp))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedHp)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(4.dp))
                            .background(barColor)
                    )
                }
            }
            Spacer(Modifier.height(3.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = subtitle ?: "",
                    fontFamily = UiBodyFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                    color = Color(0xFF5A6B62)
                )
                Text(
                    text = "$hp / $maxHp",
                    fontFamily = MonoDataFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = DialogInk
                )
            }
            if (xpRatio != null) {
                Spacer(Modifier.height(3.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "EXP",
                        fontFamily = MonoDataFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 8.sp,
                        color = Color(0xFF1E3A5F)
                    )
                    Spacer(Modifier.width(4.dp))
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color(0xFF28342E))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(xpRatio)
                                .fillMaxHeight()
                                .background(XpBlue)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RetroMenuBtn(
    label: String,
    accent: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isCompact: Boolean = false,
    subLabel: String? = null,
    onClick: () -> Unit
) {
    val bgTop = if (enabled) Color(0xFFFFFFFF) else Color(0xFFE2E8F0)
    val bgBot = if (enabled) Color(0xFFEDE7D3) else Color(0xFFCBD5E1)
    Row(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(6.dp))
            .background(Brush.verticalGradient(listOf(bgTop, bgBot)))
            .border(
                width = 1.5.dp,
                color = if (enabled) DialogBorderDark.copy(alpha = 0.72f) else Color(0xFF94A3B8),
                shape = RoundedCornerShape(6.dp)
            )
            .clickable(enabled = enabled, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(6.dp)
                .fillMaxHeight()
                .background(if (enabled) accent else Color(0xFF94A3B8))
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = "▸",
            color = if (enabled) accent else Color(0xFF94A3B8),
            fontSize = if (isCompact) 9.sp else 11.sp,
            fontWeight = FontWeight.Black
        )
        Spacer(Modifier.width(3.dp))
        Column(modifier = Modifier.padding(end = 6.dp)) {
            Text(
                text = label,
                color = if (enabled) DialogInk else Color(0xFF64748B),
                fontFamily = if (isCompact) UiBodyFont else PixelDisplayFont,
                fontWeight = FontWeight.Bold,
                fontSize = if (isCompact) 11.sp else 9.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subLabel != null) {
                Text(
                    text = subLabel,
                    color = if (enabled) Color(0xFF475569) else Color(0xFF94A3B8),
                    fontFamily = MonoDataFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 8.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

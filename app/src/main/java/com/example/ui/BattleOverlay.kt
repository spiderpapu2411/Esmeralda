package com.example.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.engine.CreatureSpriteView
import com.example.model.Creature
import com.example.model.ElementType
import com.example.model.MoveData
import com.example.model.PartyMember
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
    potions: Int,
    spheres: Int,
    onSelectMenu: (BattleMenuMode) -> Unit,
    onUseMove: (MoveData) -> Unit,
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

    Box(modifier = Modifier.fillMaxSize()) {
        // 16-bit emerald meadow battle arena background
        AsyncImage(
            model = R.drawable.img_battle_bg_meadow,
            contentDescription = "Arena de batalla pixel art",
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Row: Enemy status card (left) + Enemy sprite (right)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                StatusPlate(
                    name = enemyCreature?.name ?: "Rival",
                    level = enemyLevel,
                    hp = battle.enemyHp,
                    maxHp = battle.enemyMaxHp,
                    xpRatio = null,
                    subtitle = if (battle.isWild) "Salvaje" else (battle.trainer?.name ?: "Entrenador"),
                    modifier = Modifier.width(230.dp)
                )
                Box(
                    modifier = Modifier
                        .size(126.dp)
                        .padding(end = 18.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CreatureSpriteView(
                        creature = enemyCreature,
                        preferBack = false,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // Middle Row: Player sprite (left) + Player status card (right)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .size(134.dp)
                        .padding(start = 18.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CreatureSpriteView(
                        creature = playerCreature,
                        preferBack = true,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                if (playerMember != null) {
                    val xpNeeded = (playerMember.level * 20).coerceAtLeast(1)
                    StatusPlate(
                        name = playerMember.nickname,
                        level = playerMember.level,
                        hp = playerMember.currentHp,
                        maxHp = playerMember.maxHp,
                        xpRatio = (playerMember.xp.toFloat() / xpNeeded).coerceIn(0f, 1f),
                        subtitle = null,
                        modifier = Modifier.width(240.dp)
                    )
                }
            }

            // Bottom Row: Classic Retro Cream Dialog Box + 2x2 Action Menu
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Dialog box
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = DialogCream,
                    modifier = Modifier
                        .weight(1.15f)
                        .fillMaxHeight()
                        .border(3.dp, DialogBorderDark, RoundedCornerShape(12.dp))
                        .padding(2.dp)
                        .border(1.5.dp, DialogBorderAccent, RoundedCornerShape(10.dp))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = battle.message,
                            fontFamily = UiBodyFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            color = DialogInk,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Right action panel
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = DialogCream,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .border(3.dp, DialogBorderDark, RoundedCornerShape(12.dp))
                ) {
                    when (battle.menuMode) {
                        BattleMenuMode.MAIN -> Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                BattleBtn("LUCHAR", BattleRed, Modifier.weight(1f), !battle.locked) {
                                    onSelectMenu(BattleMenuMode.MOVES)
                                }
                                BattleBtn("EQUIPO", EmeraldPrimary, Modifier.weight(1f), !battle.locked) {
                                    onSelectMenu(BattleMenuMode.PARTY)
                                }
                            }
                            Row(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                BattleBtn("OBJETO", Color(0xFFD97706), Modifier.weight(1f), !battle.locked) {
                                    onSelectMenu(BattleMenuMode.BAG)
                                }
                                BattleBtn("HUIR", WaterBlue, Modifier.weight(1f), !battle.locked) {
                                    onFlee()
                                }
                            }
                        }

                        BattleMenuMode.MOVES -> {
                            val moves = playerCreature?.moves.orEmpty().ifEmpty { listOf(MoveData()) }
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    moves.getOrNull(0)?.let { m ->
                                        BattleBtn(m.name, ElementType.fromKey(m.elementType).color, Modifier.weight(1f), !battle.locked) { onUseMove(m) }
                                    }
                                    moves.getOrNull(1)?.let { m ->
                                        BattleBtn(m.name, ElementType.fromKey(m.elementType).color, Modifier.weight(1f), !battle.locked) { onUseMove(m) }
                                    } ?: BattleBtn("Volver", Color(0xFF64748B), Modifier.weight(1f), true) { onSelectMenu(BattleMenuMode.MAIN) }
                                }
                                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    moves.getOrNull(2)?.let { m ->
                                        BattleBtn(m.name, ElementType.fromKey(m.elementType).color, Modifier.weight(1f), !battle.locked) { onUseMove(m) }
                                    } ?: BattleBtn("Volver", Color(0xFF64748B), Modifier.weight(1f), true) { onSelectMenu(BattleMenuMode.MAIN) }
                                    moves.getOrNull(3)?.let { m ->
                                        BattleBtn(m.name, ElementType.fromKey(m.elementType).color, Modifier.weight(1f), !battle.locked) { onUseMove(m) }
                                    } ?: BattleBtn("Atrás", Color(0xFF475569), Modifier.weight(1f), true) { onSelectMenu(BattleMenuMode.MAIN) }
                                }
                            }
                        }

                        BattleMenuMode.BAG -> Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                BattleBtn("Poción ($potions)", EmeraldPrimary, Modifier.weight(1f), potions > 0 && !battle.locked) {
                                    onUsePotion()
                                }
                                BattleBtn("Esfera ($spheres)", BattleRed, Modifier.weight(1f), spheres > 0 && !battle.locked) {
                                    onThrowSphere()
                                }
                            }
                            BattleBtn("Volver", Color(0xFF475569), Modifier.fillMaxWidth().weight(0.8f), true) {
                                onSelectMenu(BattleMenuMode.MAIN)
                            }
                        }

                        BattleMenuMode.PARTY -> Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                party.take(3).forEachIndexed { idx, m ->
                                    BattleBtn(
                                        "${m.nickname} ${m.currentHp}",
                                        if (idx == battle.playerIndex) Color(0xFF0F766E) else Color(0xFF334155),
                                        Modifier.weight(1f),
                                        m.currentHp > 0 && idx != battle.playerIndex
                                    ) { onSwitchCreature(idx) }
                                }
                            }
                            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                party.drop(3).take(2).forEachIndexed { offset, m ->
                                    val idx = offset + 3
                                    BattleBtn(
                                        "${m.nickname} ${m.currentHp}",
                                        Color(0xFF334155),
                                        Modifier.weight(1f),
                                        m.currentHp > 0 && idx != battle.playerIndex
                                    ) { onSwitchCreature(idx) }
                                }
                                BattleBtn("Volver", Color(0xFF64748B), Modifier.weight(1f), true) {
                                    onSelectMenu(BattleMenuMode.MAIN)
                                }
                            }
                        }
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
    modifier: Modifier = Modifier
) {
    val hpFrac = (hp.toFloat() / maxHp.coerceAtLeast(1)).coerceIn(0f, 1f)
    val animatedHp by animateFloatAsState(targetValue = hpFrac, label = "hpBar")
    val barColor = when {
        animatedHp > 0.5f -> HpGreen
        animatedHp > 0.22f -> HpYellow
        else -> HpRed
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = DialogCream.copy(alpha = 0.96f),
        shadowElevation = 4.dp,
        modifier = modifier.border(2.5.dp, DialogBorderDark, RoundedCornerShape(12.dp))
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = name,
                    fontFamily = PixelDisplayFont,
                    fontSize = 10.sp,
                    color = DialogInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Nv$level",
                    fontFamily = MonoDataFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = DialogInk
                )
            }
            Spacer(Modifier.height(5.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(Color(0xFF334155))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedHp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(5.dp))
                        .background(barColor)
                )
            }
            Spacer(Modifier.height(3.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = subtitle ?: "",
                    fontSize = 10.sp,
                    color = Color(0xFF475569)
                )
                Text(
                    text = "PS $hp/$maxHp",
                    fontFamily = MonoDataFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = DialogInk
                )
            }
            if (xpRatio != null) {
                Spacer(Modifier.height(3.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color(0xFFCBD5E1))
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

@Composable
private fun BattleBtn(
    label: String,
    color: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(8.dp))
            .background(if (enabled) color else Color(0xFF94A3B8))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = Color.White,
            fontFamily = UiBodyFont,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

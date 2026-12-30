package com.example.engine

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.model.Creature
import com.example.model.Facing
import com.example.model.MapTheme
import com.example.model.SpriteCodec
import com.example.model.TileType
import com.example.model.parseHexColor
import kotlin.math.roundToInt

/**
 * Draws crisp pixel-art tiles on a Compose Canvas with GBA-inspired emerald palettes.
 */
fun androidx.compose.ui.graphics.drawscope.DrawScope.drawPixelTile(
    tile: TileType,
    theme: MapTheme,
    left: Float,
    top: Float,
    tileSize: Float,
    isPortal: Boolean = false
) {
    val px = tileSize / 8f
    val grassBase = when (theme) {
        MapTheme.EMERALD -> Color(0xFF4ADE80)
        MapTheme.FOREST -> Color(0xFF22C55E)
        MapTheme.CAVE -> Color(0xFF64748B)
        MapTheme.TOWN -> Color(0xFF55C97B)
    }
    val grassAccent = when (theme) {
        MapTheme.EMERALD -> Color(0xFF22C55E)
        MapTheme.FOREST -> Color(0xFF15803D)
        MapTheme.CAVE -> Color(0xFF475569)
        MapTheme.TOWN -> Color(0xFF34A863)
    }

    // Base ground
    drawRect(grassBase, Offset(left, top), Size(tileSize + 0.5f, tileSize + 0.5f))
    // Subtle checkerboard blade detail
    drawRect(grassAccent.copy(alpha = 0.22f), Offset(left + px, top + px), Size(px * 1.5f, px))
    drawRect(grassAccent.copy(alpha = 0.18f), Offset(left + px * 5, top + px * 5), Size(px * 1.5f, px))

    when (tile) {
        TileType.GRASS -> Unit

        TileType.TALL_GRASS -> {
            drawRect(Color(0xFF14532D).copy(alpha = 0.28f), Offset(left, top + px * 5), Size(tileSize, px * 3))
            val blade = Color(0xFF15803D)
            val tip = Color(0xFF86EFAC)
            for (i in 0..3) {
                val bx = left + px * (0.4f + i * 2f)
                drawRect(blade, Offset(bx, top + px * 2.4f), Size(px * 1.3f, px * 4.8f))
                drawRect(tip, Offset(bx + px * 0.2f, top + px * 1.8f), Size(px * 0.9f, px * 1.2f))
            }
        }

        TileType.PATH -> {
            val dirt = if (theme == MapTheme.CAVE) Color(0xFF94A3B8) else Color(0xFFE7CE9B)
            val edge = if (theme == MapTheme.CAVE) Color(0xFF475569) else Color(0xFFC5A66D)
            drawRect(dirt, Offset(left, top), Size(tileSize + 0.5f, tileSize + 0.5f))
            drawRect(edge.copy(alpha = 0.45f), Offset(left + px * 1, top + px * 2), Size(px, px))
            drawRect(edge.copy(alpha = 0.45f), Offset(left + px * 5.5f, top + px * 5), Size(px, px))
            drawRect(Color.White.copy(alpha = 0.2f), Offset(left + px * 3, top + px * 1.2f), Size(px, px))
        }

        TileType.WATER -> {
            drawRect(Color(0xFF2563EB), Offset(left, top), Size(tileSize + 0.5f, tileSize + 0.5f))
            drawRect(Color(0xFF38BDF8), Offset(left + px * 1, top + px * 1.8f), Size(px * 3.5f, px * 0.8f))
            drawRect(Color(0xFF7DD3FC), Offset(left + px * 4, top + px * 5.2f), Size(px * 2.8f, px * 0.8f))
        }

        TileType.TREE -> {
            // Trunk
            drawRect(Color(0xFF5C3A21), Offset(left + px * 3, top + px * 5.5f), Size(px * 2, px * 2.5f))
            // Layered emerald canopy
            drawRect(Color(0xFF064E3B), Offset(left + px * 0.6f, top + px * 1.4f), Size(px * 6.8f, px * 4.8f))
            drawRect(Color(0xFF047857), Offset(left + px * 1.1f, top + px * 0.8f), Size(px * 5.8f, px * 4.4f))
            drawRect(Color(0xFF10B981), Offset(left + px * 1.8f, top + px * 1.1f), Size(px * 4.4f, px * 2.2f))
            drawRect(Color(0xFF6EE7B7), Offset(left + px * 2.2f, top + px * 1.3f), Size(px * 1.8f, px))
        }

        TileType.WALL -> {
            drawRect(Color(0xFFF3E7C9), Offset(left, top), Size(tileSize + 0.5f, tileSize + 0.5f))
            drawRect(Color(0xFFD6C39B), Offset(left, top + px * 6.6f), Size(tileSize + 0.5f, px * 1.4f))
            // Pixel window
            drawRect(Color(0xFF1E293B), Offset(left + px * 2.2f, top + px * 2), Size(px * 3.6f, px * 3))
            drawRect(Color(0xFF38BDF8), Offset(left + px * 2.6f, top + px * 2.4f), Size(px * 2.8f, px * 2.2f))
        }

        TileType.ROOF -> {
            drawRect(Color(0xFFB91C1C), Offset(left, top), Size(tileSize + 0.5f, tileSize + 0.5f))
            drawRect(Color(0xFFDC2626), Offset(left, top + px * 1.2f), Size(tileSize + 0.5f, px * 2.2f))
            drawRect(Color(0xFF7F1D1D), Offset(left, top + px * 6.5f), Size(tileSize + 0.5f, px * 1.5f))
            drawRect(Color(0xFFFCA5A5).copy(alpha = 0.35f), Offset(left, top + px * 0.6f), Size(tileSize + 0.5f, px * 0.7f))
        }

        TileType.DOOR -> {
            drawRect(Color(0xFFC5A66D), Offset(left, top), Size(tileSize + 0.5f, tileSize + 0.5f))
            drawRect(Color(0xFF451A03), Offset(left + px * 1.4f, top + px * 1.2f), Size(px * 5.2f, px * 6.2f))
            drawRect(Color(0xFFF59E0B), Offset(left + px * 5.1f, top + px * 4f), Size(px * 0.9f, px * 0.9f))
        }

        TileType.FLOWER -> {
            drawRect(Color(0xFFF472B6), Offset(left + px * 1.5f, top + px * 2), Size(px * 1.6f, px * 1.6f))
            drawRect(Color(0xFFFACC15), Offset(left + px * 1.9f, top + px * 2.4f), Size(px * 0.8f, px * 0.8f))
            drawRect(Color(0xFF38BDF8), Offset(left + px * 5f, top + px * 4.5f), Size(px * 1.6f, px * 1.6f))
            drawRect(Color(0xFFFFFFFF), Offset(left + px * 5.4f, top + px * 4.9f), Size(px * 0.8f, px * 0.8f))
        }
    }

    if (isPortal) {
        drawRoundRect(
            color = Color(0xFFF59E0B).copy(alpha = 0.85f),
            topLeft = Offset(left + px * 0.7f, top + px * 0.7f),
            size = Size(tileSize - px * 1.4f, tileSize - px * 1.4f),
            cornerRadius = CornerRadius(px, px),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = px * 0.8f)
        )
    }
}

/**
 * Draws a crisp retro RPG overworld character (player or NPC/trainer).
 */
fun androidx.compose.ui.graphics.drawscope.DrawScope.drawCharacterSprite(
    left: Float,
    top: Float,
    tileSize: Float,
    facing: Facing,
    styleId: Int,
    bobOffset: Float = 0f,
    isDefeated: Boolean = false
) {
    val px = tileSize / 8f
    val y = top + bobOffset
    val coatColor = when (styleId % 6) {
        0 -> Color(0xFF059669) // Emerald player hero
        1 -> Color(0xFFDC2626) // Rival red jacket
        2 -> Color(0xFFEC4899) // Healer pink coat
        3 -> Color(0xFF2563EB) // Blue explorer
        4 -> Color(0xFFD97706) // Amber guide
        else -> Color(0xFF7C3AED) // Violet trainer
    }
    val hatColor = if (styleId == 0) Color(0xFFF8FAFC) else coatColor.copy(alpha = 0.9f)

    // Shadow
    drawOval(
        color = Color.Black.copy(alpha = 0.28f),
        topLeft = Offset(left + px * 1.4f, top + px * 6.5f),
        size = Size(px * 5.2f, px * 1.4f)
    )
    // Boots
    drawRect(Color(0xFF1E293B), Offset(left + px * 2.1f, y + px * 5.8f), Size(px * 1.5f, px * 1.5f))
    drawRect(Color(0xFF1E293B), Offset(left + px * 4.4f, y + px * 5.8f), Size(px * 1.5f, px * 1.5f))
    // Torso / Jacket
    drawRect(coatColor, Offset(left + px * 1.6f, y + px * 3.4f), Size(px * 4.8f, px * 2.6f))
    // Head
    drawRect(Color(0xFFFDE68A), Offset(left + px * 2f, y + px * 1.6f), Size(px * 4f, px * 2.1f))
    // Hat / Hair
    drawRect(hatColor, Offset(left + px * 1.5f, y + px * 0.5f), Size(px * 5f, px * 1.5f))
    if (styleId == 0) {
        drawRect(Color(0xFF10B981), Offset(left + px * 1.5f, y + px * 1.4f), Size(px * 5f, px * 0.6f))
    }
    // Eyes oriented by facing
    if (facing != Facing.UP) {
        val eyeShift = when (facing) {
            Facing.LEFT -> -px * 0.5f
            Facing.RIGHT -> px * 0.5f
            else -> 0f
        }
        drawRect(Color(0xFF111827), Offset(left + px * 2.7f + eyeShift, y + px * 2.3f), Size(px * 0.7f, px * 0.9f))
        drawRect(Color(0xFF111827), Offset(left + px * 4.6f + eyeShift, y + px * 2.3f), Size(px * 0.7f, px * 0.9f))
    }
    // Optional indicator for active trainer battle
    if (!isDefeated && styleId == 1) {
        drawRect(Color(0xFFFACC15), Offset(left + px * 3.5f, y - px * 0.8f), Size(px * 1f, px * 1.1f))
    }
}

/**
 * Renders either the user's custom sprite (gallery import or pixel editor) with
 * FilterQuality.None crispness, or an editable pixel silhouette placeholder.
 */
@Composable
fun CreatureSpriteView(
    creature: Creature?,
    preferBack: Boolean = false,
    modifier: Modifier = Modifier
) {
    val base64 = remember(creature, preferBack) {
        if (creature == null) null
        else if (preferBack && !creature.backSpriteBase64.isNullOrBlank()) creature.backSpriteBase64
        else creature.frontSpriteBase64
    }
    val bitmap = remember(base64) { SpriteCodec.decodeBase64ToImageBitmap(base64) }
    val silhouette = remember(creature?.silhouetteId) {
        SpriteCodec.silhouetteGrid(creature?.silhouetteId ?: 0)
    }
    val accent = remember(creature?.accentColorHex) {
        parseHexColor(creature?.accentColorHex)
    }

    Canvas(modifier = modifier) {
        if (bitmap != null) {
            val side = minOf(size.width, size.height).roundToInt()
            val offsetX = ((size.width - side) / 2f).roundToInt()
            val offsetY = ((size.height - side) / 2f).roundToInt()
            drawImage(
                image = bitmap,
                dstOffset = IntOffset(offsetX, offsetY),
                dstSize = IntSize(side, side),
                filterQuality = FilterQuality.None
            )
        } else {
            val rows = silhouette.size
            val cols = silhouette.firstOrNull()?.length ?: 12
            val cell = minOf(size.width / cols, size.height / rows)
            val ox = (size.width - cell * cols) / 2f
            val oy = (size.height - cell * rows) / 2f
            for (r in 0 until rows) {
                val line = silhouette[r]
                for (c in 0 until line.length) {
                    if (line[c] == '1') {
                        drawRect(
                            color = accent.copy(alpha = 0.85f),
                            topLeft = Offset(ox + c * cell, oy + r * cell),
                            size = Size(cell + 0.5f, cell + 0.5f)
                        )
                    } else if (line[c] == '0') {
                        drawRect(
                            color = Color.White,
                            topLeft = Offset(ox + c * cell, oy + r * cell),
                            size = Size(cell + 0.5f, cell + 0.5f)
                        )
                    }
                }
            }
        }
    }
}

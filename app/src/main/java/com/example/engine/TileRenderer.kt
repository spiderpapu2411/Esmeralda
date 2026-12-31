package com.example.engine

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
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
 * Helper to place a crisp pixel block on a 16x16 grid within a tile rect.
 */
private fun DrawScope.px(
    left: Float,
    top: Float,
    unit: Float,
    x: Int,
    y: Int,
    w: Int = 1,
    h: Int = 1,
    color: Color
) {
    drawRect(
        color = color,
        topLeft = Offset(left + x * unit, top + y * unit),
        size = Size(w * unit + 0.6f, h * unit + 0.6f)
    )
}

/**
 * Draws rich, original 16x16 GBA-inspired emerald pixel-art tiles on a Canvas.
 * If the user uploaded or drew a custom sprite for a tile, it overrides the default
 * with crisp nearest-neighbor scaling (FilterQuality.None).
 */
private fun shiftColor(base: Color, factor: Float): Color = Color(
    red = (base.red * factor).coerceIn(0f, 1f),
    green = (base.green * factor).coerceIn(0f, 1f),
    blue = (base.blue * factor).coerceIn(0f, 1f),
    alpha = base.alpha
)

fun DrawScope.drawPixelTile(
    tile: TileType,
    theme: MapTheme,
    left: Float,
    top: Float,
    tileSize: Float,
    isPortal: Boolean = false,
    animTick: Int = 0,
    customBitmap: ImageBitmap? = null,
    customGroundColor: Color? = null
) {
    val unit = tileSize / 16f

    // Always draw crisp base ground first so transparent custom sprites sit nicely on ground
    val grassBase = when (theme) {
        MapTheme.EMERALD -> Color(0xFF66C256)
        MapTheme.FOREST -> Color(0xFF3E9C48)
        MapTheme.CAVE -> Color(0xFF6B7785)
        MapTheme.TOWN -> Color(0xFF72CA60)
        MapTheme.SNOW -> Color(0xFFDCEEFB)
        MapTheme.DESERT -> Color(0xFFE2B96E)
        MapTheme.VOLCANO -> Color(0xFF7A4236)
        MapTheme.BEACH -> Color(0xFFF2DCA0)
        MapTheme.SWAMP -> Color(0xFF4F6B4E)
        MapTheme.RUINS -> Color(0xFF8A8174)
        MapTheme.NIGHT -> Color(0xFF2C4246)
        MapTheme.CUSTOM -> customGroundColor ?: Color(0xFF34D399)
    }
    val grassMid = shiftColor(grassBase, 0.84f)
    val grassLight = shiftColor(grassBase, 1.18f)
    val grassShadow = shiftColor(grassBase, 0.68f)

    drawRect(grassBase, Offset(left, top), Size(tileSize + 0.7f, tileSize + 0.7f))

    if (customBitmap != null) {
        drawImage(
            image = customBitmap,
            dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
            dstSize = IntSize(tileSize.roundToInt().coerceAtLeast(1), tileSize.roundToInt().coerceAtLeast(1)),
            filterQuality = FilterQuality.None
        )
        if (isPortal) drawPortalFrame(left, top, tileSize, unit)
        return
    }

    // Subtle organic 16x16 ground tufts
    px(left, top, unit, 2, 2, 1, 1, grassLight)
    px(left, top, unit, 3, 3, 1, 1, grassMid)
    px(left, top, unit, 11, 4, 2, 1, grassMid)
    px(left, top, unit, 12, 3, 1, 1, grassLight)
    px(left, top, unit, 5, 11, 1, 1, grassLight)
    px(left, top, unit, 6, 12, 2, 1, grassMid)
    px(left, top, unit, 13, 13, 1, 1, grassShadow)
    px(left, top, unit, 1, 9, 1, 1, grassShadow)

    when (tile) {
        TileType.GRASS -> {
            // Extra delicate clover/blade dither for lush emerald meadows
            px(left, top, unit, 8, 6, 1, 1, grassLight)
            px(left, top, unit, 8, 7, 1, 1, grassMid)
            px(left, top, unit, 3, 13, 2, 1, grassMid)
        }

        TileType.TALL_GRASS -> {
            val baseDark = Color(0xFF14522E)
            val bladeDark = Color(0xFF1E7438)
            val bladeMid = Color(0xFF34A848)
            val bladeTip = Color(0xFF7AE868)
            val bladeHi = Color(0xFFB4F898)
            val sway = if (animTick % 2 == 0) 0 else 1

            // Deep grounded shadow pocket
            px(left, top, unit, 0, 12, 16, 4, baseDark)
            px(left, top, unit, 1, 11, 14, 1, bladeDark)
            px(left, top, unit, 0, 7, 16, 5, bladeDark)

            // Layered jagged blades (3 lush rows)
            val xs = intArrayOf(0, 3, 6, 9, 12, 14)
            for (i in xs.indices) {
                val bx = xs[i]
                val s = if (i % 2 == 0) sway else -sway
                val topY = if (i % 2 == 0) 2 else 3
                // Shadow stem
                px(left, top, unit, bx, topY + 2, 2, 12 - topY, bladeDark)
                // Main mid blade
                px(left, top, unit, (bx + s).coerceIn(0, 14), topY + 1, 2, 6, bladeMid)
                // Bright sunlit tip
                px(left, top, unit, (bx + s).coerceIn(0, 15), topY, 1, 2, bladeTip)
                if (i % 2 == 0) {
                    px(left, top, unit, (bx + s).coerceIn(0, 15), topY, 1, 1, bladeHi)
                }
            }
            // Lower front tuft highlights
            px(left, top, unit, 2, 9, 2, 4, bladeMid)
            px(left, top, unit, 2, 8, 1, 2, bladeTip)
            px(left, top, unit, 7, 8, 2, 5, bladeMid)
            px(left, top, unit, 8, 7, 1, 2, bladeTip)
            px(left, top, unit, 12, 9, 2, 4, bladeMid)
            px(left, top, unit, 12, 8, 1, 2, bladeTip)
        }

        TileType.PATH -> {
            val dirtMain = if (theme == MapTheme.CAVE) Color(0xFF9AA7B4) else Color(0xFFEBD6A2)
            val dirtLight = if (theme == MapTheme.CAVE) Color(0xFFB7C3CE) else Color(0xFFF6E7BE)
            val dirtDark = if (theme == MapTheme.CAVE) Color(0xFF6D7A87) else Color(0xFFCBB076)
            val pebble = if (theme == MapTheme.CAVE) Color(0xFF535E6B) else Color(0xFFB09158)

            drawRect(dirtMain, Offset(left, top), Size(tileSize + 0.7f, tileSize + 0.7f))
            // Soft pixel border texture
            px(left, top, unit, 0, 0, 16, 1, dirtDark.copy(alpha = 0.45f))
            px(left, top, unit, 0, 15, 16, 1, dirtDark.copy(alpha = 0.5f))
            // Pebbles & highlights
            px(left, top, unit, 2, 3, 2, 1, dirtLight)
            px(left, top, unit, 9, 2, 2, 1, dirtDark)
            px(left, top, unit, 10, 3, 1, 1, pebble)
            px(left, top, unit, 4, 8, 3, 2, dirtLight)
            px(left, top, unit, 5, 10, 2, 1, dirtDark)
            px(left, top, unit, 12, 10, 2, 1, dirtDark)
            px(left, top, unit, 13, 9, 1, 1, pebble)
            px(left, top, unit, 2, 13, 2, 1, dirtDark)
            px(left, top, unit, 8, 13, 2, 1, dirtLight)
        }

        TileType.WATER -> {
            val deep = Color(0xFF1F66AC)
            val mid = Color(0xFF2D88D6)
            val bright = Color(0xFF58B8F2)
            val foam = Color(0xFFC6EEFF)
            val shift = (animTick % 2) * 3

            drawRect(mid, Offset(left, top), Size(tileSize + 0.7f, tileSize + 0.7f))
            // Horizontal wave depth bands
            px(left, top, unit, 0, 0, 16, 2, deep)
            px(left, top, unit, 0, 7, 16, 2, deep)
            px(left, top, unit, 0, 14, 16, 2, deep)
            // Sparkling animated ripples
            px(left, top, unit, (1 + shift) % 13, 3, 4, 1, bright)
            px(left, top, unit, (2 + shift) % 14, 3, 2, 1, foam)
            px(left, top, unit, (8 + shift) % 12, 5, 4, 1, bright)
            px(left, top, unit, (3 + 16 - shift) % 12, 10, 5, 1, bright)
            px(left, top, unit, (4 + 16 - shift) % 13, 10, 2, 1, foam)
            px(left, top, unit, (10 + 16 - shift) % 13, 12, 3, 1, bright)
        }

        TileType.TREE -> {
            val shadow = Color(0xFF0A2E1A).copy(alpha = 0.45f)
            val trunkDark = Color(0xFF3E2412)
            val trunkMid = Color(0xFF6B4122)
            val trunkLight = Color(0xFF905C34)
            val leafOutline = Color(0xFF0B3D24)
            val leafDark = Color(0xFF166236)
            val leafMid = Color(0xFF289646)
            val leafBright = Color(0xFF4CC458)
            val leafSpec = Color(0xFF92EA78)

            // Ground shadow
            px(left, top, unit, 2, 13, 12, 2, shadow)
            px(left, top, unit, 4, 15, 8, 1, shadow)

            // Trunk
            px(left, top, unit, 6, 11, 4, 4, trunkDark)
            px(left, top, unit, 7, 11, 2, 4, trunkMid)
            px(left, top, unit, 7, 11, 1, 3, trunkLight)

            // Outer silhouette rounded canopy
            px(left, top, unit, 4, 0, 8, 1, leafOutline)
            px(left, top, unit, 2, 1, 12, 2, leafOutline)
            px(left, top, unit, 1, 3, 14, 7, leafOutline)
            px(left, top, unit, 2, 10, 12, 2, leafOutline)

            // Deep lower foliage shade
            px(left, top, unit, 2, 8, 12, 3, leafDark)
            px(left, top, unit, 3, 10, 10, 1, leafDark)

            // Rich emerald mid canopy
            px(left, top, unit, 2, 3, 12, 6, leafMid)
            px(left, top, unit, 3, 2, 10, 7, leafMid)
            px(left, top, unit, 4, 1, 8, 2, leafMid)

            // Sunlit top-left scalloped tiers (classic GBA tree volume)
            px(left, top, unit, 4, 1, 7, 2, leafBright)
            px(left, top, unit, 3, 3, 9, 3, leafBright)
            px(left, top, unit, 2, 5, 5, 2, leafBright)
            px(left, top, unit, 9, 5, 4, 2, leafBright)
            // Specular leaf crowns
            px(left, top, unit, 5, 2, 2, 1, leafSpec)
            px(left, top, unit, 8, 2, 2, 1, leafSpec)
            px(left, top, unit, 4, 4, 2, 1, leafSpec)
            px(left, top, unit, 7, 4, 2, 1, leafSpec)
            // Under-canopy notch shadows
            px(left, top, unit, 5, 7, 2, 1, leafDark)
            px(left, top, unit, 9, 7, 2, 1, leafDark)
        }

        TileType.WALL -> {
            val plaster = Color(0xFFF5EDD8)
            val plasterShade = Color(0xFFDECFA8)
            val timber = Color(0xFF5D3A22)
            val stone = Color(0xFF9EA59E)
            val stoneDark = Color(0xFF6B736B)
            val winFrame = Color(0xFF28343E)
            val winGlass = Color(0xFF3E94D8)
            val winLight = Color(0xFF8CD6FA)
            val winSpec = Color(0xFFE6FAFF)

            drawRect(plaster, Offset(left, top), Size(tileSize + 0.7f, tileSize + 0.7f))
            // Timber corner posts & siding lines
            px(left, top, unit, 0, 0, 1, 16, timber)
            px(left, top, unit, 15, 0, 1, 16, timber)
            px(left, top, unit, 1, 0, 14, 1, plasterShade)
            px(left, top, unit, 1, 4, 14, 1, plasterShade)
            px(left, top, unit, 1, 8, 14, 1, plasterShade)
            // Stone foundation
            px(left, top, unit, 0, 12, 16, 4, stone)
            px(left, top, unit, 0, 15, 16, 1, stoneDark)
            px(left, top, unit, 5, 12, 1, 4, stoneDark)
            px(left, top, unit, 11, 12, 1, 4, stoneDark)
            // Crisp multi-pane window
            px(left, top, unit, 4, 3, 8, 7, winFrame)
            px(left, top, unit, 5, 4, 6, 5, winGlass)
            px(left, top, unit, 5, 4, 3, 2, winLight)
            px(left, top, unit, 5, 4, 1, 1, winSpec)
            // Window muntin cross & sill
            px(left, top, unit, 7, 4, 2, 5, winFrame)
            px(left, top, unit, 5, 6, 6, 1, winFrame)
            px(left, top, unit, 3, 10, 10, 1, timber)
        }

        TileType.ROOF -> {
            // Emerald-teal scalloped ceramic roof tiles
            val roofOutline = Color(0xFF06342E)
            val roofDark = Color(0xFF0B5248)
            val roofMid = Color(0xFF137D6D)
            val roofBright = Color(0xFF28B098)
            val roofHi = Color(0xFF6FE0C6)

            drawRect(roofMid, Offset(left, top), Size(tileSize + 0.7f, tileSize + 0.7f))
            // Ridge highlight at top
            px(left, top, unit, 0, 0, 16, 2, roofBright)
            px(left, top, unit, 0, 0, 16, 1, roofHi)
            // Shingle rows
            val rows = intArrayOf(3, 7, 11)
            for (r in rows) {
                val offset = if (r == 7) 2 else 0
                px(left, top, unit, 0, r + 2, 16, 1, roofDark)
                for (c in 0..4) {
                    val sx = (c * 4 + offset) % 16
                    px(left, top, unit, sx, r, 3, 1, roofBright)
                    px(left, top, unit, (sx + 3) % 16, r, 1, 2, roofOutline)
                }
            }
            // Eave shadow at bottom
            px(left, top, unit, 0, 14, 16, 2, roofOutline)
        }

        TileType.DOOR -> {
            val stone = Color(0xFFCBB076)
            val frame = Color(0xFF3E2212)
            val woodDark = Color(0xFF6B3A1E)
            val woodMid = Color(0xFF94562C)
            val woodLight = Color(0xFFB57242)
            val knob = Color(0xFFFAD84E)
            val mat = Color(0xFFB02E2E)

            drawRect(Color(0xFFF5EDD8), Offset(left, top), Size(tileSize + 0.7f, tileSize + 0.7f))
            // Foundation edges
            px(left, top, unit, 0, 12, 16, 4, stone)
            // Door frame
            px(left, top, unit, 2, 1, 12, 13, frame)
            // Wooden panel
            px(left, top, unit, 3, 2, 10, 11, woodMid)
            px(left, top, unit, 4, 3, 3, 4, woodLight)
            px(left, top, unit, 9, 3, 3, 4, woodDark)
            px(left, top, unit, 4, 8, 3, 4, woodDark)
            px(left, top, unit, 9, 8, 3, 4, woodDark)
            // Brass knob
            px(left, top, unit, 10, 7, 2, 2, knob)
            // Welcome mat
            px(left, top, unit, 3, 14, 10, 2, mat)
            px(left, top, unit, 4, 14, 8, 1, Color(0xFFE06058))
        }

        TileType.FLOWER -> {
            val stem = Color(0xFF287A32)
            val yellow = Color(0xFFF8D830)
            val white = Color(0xFFFFFFFF)
            val pink = Color(0xFFF870A8)
            val red = Color(0xFFEA3C3C)

            // Flower cluster 1 (top-left, white/gold)
            px(left, top, unit, 4, 6, 1, 2, stem)
            px(left, top, unit, 3, 3, 3, 3, white)
            px(left, top, unit, 4, 4, 1, 1, yellow)

            // Flower cluster 2 (right, vibrant emerald-region coral/pink)
            px(left, top, unit, 11, 9, 1, 2, stem)
            px(left, top, unit, 10, 6, 3, 3, pink)
            px(left, top, unit, 11, 7, 1, 1, red)

            // Flower cluster 3 (bottom-left, tiny buttercup)
            px(left, top, unit, 6, 13, 1, 2, stem)
            px(left, top, unit, 5, 11, 2, 2, yellow)
            px(left, top, unit, 6, 12, 1, 1, white)
        }
    }

    if (isPortal) drawPortalFrame(left, top, tileSize, unit)
}

private fun DrawScope.drawPortalFrame(left: Float, top: Float, tileSize: Float, unit: Float) {
    drawRoundRect(
        color = Color(0xFFFACC15).copy(alpha = 0.9f),
        topLeft = Offset(left + unit, top + unit),
        size = Size(tileSize - unit * 2f, tileSize - unit * 2f),
        cornerRadius = CornerRadius(unit * 1.5f, unit * 1.5f),
        style = Stroke(width = unit * 1.1f)
    )
}

/**
 * Draws a classic GBA-style pixel-art wooden signpost on a tile.
 */
fun DrawScope.drawSignpost(left: Float, top: Float, tileSize: Float) {
    val unit = tileSize / 16f
    val shadow = Color(0xFF0A2E1A).copy(alpha = 0.35f)
    val outline = Color(0xFF2B180C)
    val postDark = Color(0xFF5A341A)
    val postLight = Color(0xFF8C5A32)
    val boardMid = Color(0xFFB87F46)
    val boardHi = Color(0xFFD9A66C)
    val boardDark = Color(0xFF845227)
    val textLine = Color(0xFF472B14)

    // Ground shadow
    px(left, top, unit, 4, 13, 8, 2, shadow)
    // Post
    px(left, top, unit, 6, 9, 4, 5, outline)
    px(left, top, unit, 7, 9, 2, 4, postLight)
    px(left, top, unit, 8, 10, 1, 3, postDark)
    // Plaque frame & wood fill
    px(left, top, unit, 1, 2, 14, 8, outline)
    px(left, top, unit, 2, 3, 12, 6, boardMid)
    px(left, top, unit, 2, 3, 12, 1, boardHi)
    px(left, top, unit, 2, 8, 12, 1, boardDark)
    // Pixel-art engraved text lines
    px(left, top, unit, 4, 5, 8, 1, textLine)
    px(left, top, unit, 4, 7, 5, 1, textLine)
}

private val shinyFallbackColorFilter = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            1.15f, 0.25f, 0.0f, 0f, 18f,
            0.05f, 1.08f, 0.12f, 0f, 14f,
            0.0f, 0.18f, 0.65f, 0f, -8f,
            0f, 0f, 0f, 1f, 0f
        )
    )
)

private fun DrawScope.drawShinySparkle(center: Offset, radius: Float, color: Color) {
    drawLine(color, Offset(center.x - radius, center.y), Offset(center.x + radius, center.y), strokeWidth = (radius * 0.36f).coerceAtLeast(1.5f))
    drawLine(color, Offset(center.x, center.y - radius), Offset(center.x, center.y + radius), strokeWidth = (radius * 0.36f).coerceAtLeast(1.5f))
    drawCircle(Color.White, radius = (radius * 0.28f).coerceAtLeast(1f), center = center)
}

/**
 * Draws either a built-in tile (0..8) or a user-created custom object tile (9..17)
 * layered neatly over the current biome's ground color.
 */
fun DrawScope.drawPixelTileById(
    tileId: Int,
    theme: MapTheme,
    left: Float,
    top: Float,
    tileSize: Float,
    isPortal: Boolean = false,
    animTick: Int = 0,
    customBitmaps: Map<String, ImageBitmap?> = emptyMap(),
    customGroundColor: Color? = null
) {
    if (!TileType.isCustomTileId(tileId)) {
        val tile = TileType.fromId(tileId)
        drawPixelTile(
            tile = tile,
            theme = theme,
            left = left,
            top = top,
            tileSize = tileSize,
            isPortal = isPortal,
            animTick = animTick,
            customBitmap = customBitmaps["tile_${tile.id}"],
            customGroundColor = customGroundColor
        )
        return
    }

    val idx = TileType.customTileIndex(tileId)
    val unit = tileSize / 16f
    // Always paint ground first so transparent custom objects sit naturally on the map
    drawPixelTile(
        tile = TileType.GRASS,
        theme = theme,
        left = left,
        top = top,
        tileSize = tileSize,
        isPortal = false,
        animTick = animTick,
        customBitmap = customBitmaps["tile_0"],
        customGroundColor = customGroundColor
    )

    val customBmp = customBitmaps["custom_tile_$idx"]
    if (customBmp != null) {
        drawImage(
            image = customBmp,
            dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
            dstSize = IntSize(tileSize.roundToInt().coerceAtLeast(1), tileSize.roundToInt().coerceAtLeast(1)),
            filterQuality = FilterQuality.None
        )
    } else {
        // Clean pixel badge placeholder until the user draws/imports the object sprite
        drawRoundRect(
            color = Color(0xFF1F2937).copy(alpha = 0.55f),
            topLeft = Offset(left + unit * 2f, top + unit * 2f),
            size = Size(tileSize - unit * 4f, tileSize - unit * 4f),
            cornerRadius = CornerRadius(unit * 2f, unit * 2f)
        )
        drawRoundRect(
            color = Color(0xFF6EE7B7).copy(alpha = 0.85f),
            topLeft = Offset(left + unit * 2f, top + unit * 2f),
            size = Size(tileSize - unit * 4f, tileSize - unit * 4f),
            cornerRadius = CornerRadius(unit * 2f, unit * 2f),
            style = Stroke(width = unit * 0.9f)
        )
        px(left, top, unit, 7, 5, 2, 6, Color(0xFF6EE7B7))
        px(left, top, unit, 5, 7, 6, 2, Color(0xFF6EE7B7))
    }

    if (isPortal) drawPortalFrame(left, top, tileSize, unit)
}

/**
 * Draws the player's companion creature walking behind them on the overworld.
 * Uses the creature's dedicated follow sprite if set, otherwise falls back to front sprite or silhouette.
 */
fun DrawScope.drawFollowCreature(
    left: Float,
    top: Float,
    tileSize: Float,
    creature: Creature?,
    customBitmap: ImageBitmap?,
    bobOffset: Float = 0f,
    isShiny: Boolean = false
) {
    val unit = tileSize / 16f
    val y = top + bobOffset

    // Soft grounded shadow under companion
    drawOval(
        color = Color.Black.copy(alpha = 0.28f),
        topLeft = Offset(left + unit * 3f, top + unit * 12.8f),
        size = Size(unit * 10f, unit * 2.5f)
    )

    if (customBitmap != null) {
        val pad = (tileSize * 0.06f).roundToInt()
        val drawSide = (tileSize.roundToInt() - pad * 2).coerceAtLeast(1)
        drawImage(
            image = customBitmap,
            dstOffset = IntOffset(left.roundToInt() + pad, y.roundToInt() + pad / 2),
            dstSize = IntSize(drawSide, drawSide),
            filterQuality = FilterQuality.None,
            colorFilter = if (isShiny) shinyFallbackColorFilter else null
        )
    } else if (creature != null) {
        val silhouette = SpriteCodec.silhouetteGrid(creature.silhouetteId)
        val accent = if (isShiny) Color(0xFFFACC15) else parseHexColor(creature.accentColorHex)
        val rows = silhouette.size
        val cols = silhouette.firstOrNull()?.length ?: 12
        val inner = tileSize * 0.78f
        val cell = minOf(inner / cols, inner / rows)
        val ox = left + (tileSize - cell * cols) / 2f
        val oy = y + (tileSize - cell * rows) / 2f
        for (r in 0 until rows) {
            val line = silhouette[r]
            for (c in 0 until line.length) {
                if (line[c] == '1') {
                    drawRect(
                        color = accent,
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
    if (isShiny) {
        drawShinySparkle(Offset(left + unit * 13f, y + unit * 3f), unit * 1.8f, Color(0xFFFDE047))
    }
}

/**
 * Draws a rich 16x16 GBA-inspired retro RPG overworld character (protagonist or NPC/trainer).
 * Supports custom user-drawn/imported sprites with crisp FilterQuality.None scaling.
 */
fun DrawScope.drawCharacterSprite(
    left: Float,
    top: Float,
    tileSize: Float,
    facing: Facing,
    styleId: Int,
    bobOffset: Float = 0f,
    stepPhase: Int = 0,
    isDefeated: Boolean = false,
    customBitmap: ImageBitmap? = null
) {
    val unit = tileSize / 16f
    val y = top + bobOffset

    // Grounded soft oval shadow
    drawOval(
        color = Color.Black.copy(alpha = 0.30f),
        topLeft = Offset(left + unit * 2.5f, top + unit * 13f),
        size = Size(unit * 11f, unit * 2.8f)
    )

    if (customBitmap != null) {
        val pad = (tileSize * 0.02f).roundToInt()
        val drawSide = (tileSize.roundToInt() - pad * 2).coerceAtLeast(1)
        drawImage(
            image = customBitmap,
            dstOffset = IntOffset(left.roundToInt() + pad, y.roundToInt()),
            dstSize = IntSize(drawSide, drawSide),
            filterQuality = FilterQuality.None
        )
        if (!isDefeated && styleId == 1) {
            drawBattleAlert(left, y, unit)
        }
        return
    }

    val outline = Color(0xFF1A221E)
    val skin = Color(0xFFFBD4A8)
    val skinShade = Color(0xFFE0AC78)
    val shoeColor = Color(0xFF222A32)

    val (hatColor, stripeColor, hairColor, coatColor, coatShade, pantsColor) = when (styleId % 6) {
        0 -> CharacterPalette( // Emerald hero
            hat = Color(0xFFF8FAF8),
            stripe = Color(0xFF10B981),
            hair = Color(0xFF20242A),
            coat = Color(0xFF0E9F6E),
            coatShade = Color(0xFF046C4E),
            pants = Color(0xFF1E3A5F)
        )
        1 -> CharacterPalette( // Rival crimson
            hat = Color(0xFFDC2626),
            stripe = Color(0xFFFACC15),
            hair = Color(0xFF4A2512),
            coat = Color(0xFFB91C1C),
            coatShade = Color(0xFF7F1D1D),
            pants = Color(0xFF1F2937)
        )
        2 -> CharacterPalette( // Healer pink/white
            hat = Color(0xFFF472B6),
            stripe = Color(0xFFFFFFFF),
            hair = Color(0xFFEC4899),
            coat = Color(0xFFFCE7F3),
            coatShade = Color(0xFFF9A8D4),
            pants = Color(0xFFDB2777)
        )
        3 -> CharacterPalette( // Blue explorer
            hat = Color(0xFF2563EB),
            stripe = Color(0xFF93C5FD),
            hair = Color(0xFF1F2937),
            coat = Color(0xFF1D4ED8),
            coatShade = Color(0xFF1E3A8A),
            pants = Color(0xFF786848)
        )
        4 -> CharacterPalette( // Amber guide
            hat = Color(0xFFD97706),
            stripe = Color(0xFFFDE68A),
            hair = Color(0xFFD1D5DB),
            coat = Color(0xFFB45309),
            coatShade = Color(0xFF78350F),
            pants = Color(0xFF334155)
        )
        else -> CharacterPalette( // Violet specialist
            hat = Color(0xFF6D28D9),
            stripe = Color(0xFF67E8F9),
            hair = Color(0xFF4C1D95),
            coat = Color(0xFF7C3AED),
            coatShade = Color(0xFF4C1D95),
            pants = Color(0xFF1E293B)
        )
    }

    val leftFootShift = if (stepPhase == 0) 0 else -1
    val rightFootShift = if (stepPhase == 0) 0 else 1

    // Legs & Boots
    px(left, y, unit, 4, 11, 8, 2, pantsColor)
    px(left, y, unit, 4, 13 + leftFootShift.coerceAtLeast(0), 3, 2, shoeColor)
    px(left, y, unit, 9, 13 + rightFootShift.coerceAtLeast(0), 3, 2, shoeColor)
    px(left, y, unit, 4, 13 + leftFootShift.coerceAtLeast(0), 1, 1, Color(0xFF64748B))
    px(left, y, unit, 9, 13 + rightFootShift.coerceAtLeast(0), 1, 1, Color(0xFF64748B))

    // Torso / Jacket outline & fill
    px(left, y, unit, 3, 8, 10, 4, outline)
    px(left, y, unit, 4, 8, 8, 3, coatColor)
    px(left, y, unit, 4, 10, 8, 1, coatShade)
    // Center trim / shirt
    px(left, y, unit, 7, 8, 2, 3, Color(0xFFF8FAFC))
    // Arms
    px(left, y, unit, 2, 8 + rightFootShift.coerceAtLeast(0), 2, 3, coatShade)
    px(left, y, unit, 12, 8 + leftFootShift.coerceAtLeast(0), 2, 3, coatShade)
    px(left, y, unit, 2, 10 + rightFootShift.coerceAtLeast(0), 2, 1, skin)
    px(left, y, unit, 12, 10 + leftFootShift.coerceAtLeast(0), 2, 1, skin)

    // Backpack visible when facing UP
    if (facing == Facing.UP) {
        px(left, y, unit, 4, 7, 8, 4, Color(0xFF784421))
        px(left, y, unit, 5, 8, 6, 2, Color(0xFFA05A2C))
        px(left, y, unit, 7, 9, 2, 1, Color(0xFFFACC15))
    }

    // Head outline & face
    px(left, y, unit, 3, 2, 10, 6, outline)
    px(left, y, unit, 4, 3, 8, 5, skin)
    px(left, y, unit, 4, 7, 8, 1, skinShade)

    // Hat / Headband & Hair
    px(left, y, unit, 2, 1, 12, 3, outline)
    px(left, y, unit, 4, 0, 8, 2, outline)
    px(left, y, unit, 3, 1, 10, 2, hatColor)
    px(left, y, unit, 4, 1, 8, 1, hatColor)
    px(left, y, unit, 3, 3, 10, 1, stripeColor)

    // Hair tufts below hat
    if (facing == Facing.UP) {
        px(left, y, unit, 3, 3, 10, 4, hairColor)
    } else {
        px(left, y, unit, 3, 4, 1, 2, hairColor)
        px(left, y, unit, 12, 4, 1, 2, hairColor)
    }

    // Eyes by facing direction
    if (facing != Facing.UP) {
        val eyeShift = when (facing) {
            Facing.LEFT -> -1
            Facing.RIGHT -> 1
            else -> 0
        }
        px(left, y, unit, (5 + eyeShift).coerceIn(4, 10), 4, 1, 2, outline)
        px(left, y, unit, (10 + eyeShift).coerceIn(5, 11), 4, 1, 2, outline)
        // Subtle eye highlight
        px(left, y, unit, (5 + eyeShift).coerceIn(4, 10), 4, 1, 1, Color(0xFF334155))
        // Rosy blush pixels
        px(left, y, unit, (4 + eyeShift).coerceIn(4, 11), 6, 1, 1, Color(0xFFF4978E))
        px(left, y, unit, (11 + eyeShift).coerceIn(4, 11), 6, 1, 1, Color(0xFFF4978E))
    }

    // Trainer battle indicator badge
    if (!isDefeated && styleId == 1) {
        drawBattleAlert(left, y, unit)
    }
}

private fun DrawScope.drawBattleAlert(left: Float, y: Float, unit: Float) {
    px(left, y, unit, 6, -4, 4, 4, Color(0xFF1A221E))
    px(left, y, unit, 7, -3, 2, 2, Color(0xFFFACC15))
}

private data class CharacterPalette(
    val hat: Color,
    val stripe: Color,
    val hair: Color,
    val coat: Color,
    val coatShade: Color,
    val pants: Color
)

/**
 * Renders either the user's custom sprite (gallery import or pixel editor) with
 * FilterQuality.None crispness, or an editable pixel silhouette placeholder.
 */
@Composable
fun CreatureSpriteView(
    creature: Creature?,
    preferBack: Boolean = false,
    isShiny: Boolean = false,
    shinyBase64Override: String? = null,
    modifier: Modifier = Modifier
) {
    val usingCustomShiny = isShiny && !shinyBase64Override.isNullOrBlank()
    val base64 = remember(creature, preferBack, isShiny, shinyBase64Override) {
        when {
            usingCustomShiny -> shinyBase64Override
            creature == null -> null
            preferBack && !creature.backSpriteBase64.isNullOrBlank() -> creature.backSpriteBase64
            else -> creature.frontSpriteBase64
        }
    }
    val bitmap = remember(base64) { SpriteCodec.decodeBase64ToImageBitmap(base64) }
    val silhouette = remember(creature?.silhouetteId) {
        SpriteCodec.silhouetteGrid(creature?.silhouetteId ?: 0)
    }
    val accent = remember(creature?.accentColorHex, isShiny) {
        if (isShiny && !usingCustomShiny) Color(0xFFFACC15) else parseHexColor(creature?.accentColorHex)
    }

    Canvas(modifier = modifier) {
        if (bitmap != null) {
            val side = minOf(size.width, size.height).roundToInt().coerceAtLeast(1)
            val offsetX = ((size.width - side) / 2f).roundToInt()
            val offsetY = ((size.height - side) / 2f).roundToInt()
            drawImage(
                image = bitmap,
                dstOffset = IntOffset(offsetX, offsetY),
                dstSize = IntSize(side, side),
                filterQuality = FilterQuality.None,
                colorFilter = if (isShiny && !usingCustomShiny) shinyFallbackColorFilter else null
            )
        } else {
            val rows = silhouette.size
            val cols = silhouette.firstOrNull()?.length ?: 12
            val cell = minOf(size.width / cols, size.height / rows)
            val ox = (size.width - cell * cols) / 2f
            val oy = (size.height - cell * rows) / 2f

            // Grounded pixel pedestal shadow
            drawOval(
                color = Color.Black.copy(alpha = 0.22f),
                topLeft = Offset(ox + cell * 2f, oy + cell * (rows - 1.4f)),
                size = Size(cell * (cols - 4f), cell * 1.4f)
            )

            for (r in 0 until rows) {
                val line = silhouette[r]
                for (c in 0 until line.length) {
                    if (line[c] == '1') {
                        val isTop = r < 4
                        val fill = if (isTop) accent.copy(alpha = 0.95f) else accent.copy(alpha = 0.78f)
                        drawRect(
                            color = fill,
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
        if (isShiny) {
            val r = (size.minDimension * 0.09f).coerceAtLeast(4f)
            drawShinySparkle(Offset(size.width * 0.82f, size.height * 0.18f), r, Color(0xFFFDE047))
            drawShinySparkle(Offset(size.width * 0.18f, size.height * 0.30f), r * 0.72f, Color(0xFFFEF08A))
        }
    }
}

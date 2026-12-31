package com.example.model

import androidx.annotation.Keep
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.BattleRed
import com.example.ui.theme.DarkUmber
import com.example.ui.theme.ElectricGold
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.PsychicViolet
import com.example.ui.theme.RockSlate
import com.example.ui.theme.WaterBlue
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class ElementType(val key: String, val label: String, val color: Color, val hex: String) {
    NORMAL("normal", "Normal", Color(0xFFA8A29E), "#A8A29E"),
    FIRE("fire", "Fuego", BattleRed, "#EF4444"),
    WATER("water", "Agua", WaterBlue, "#3B82F6"),
    GRASS("grass", "Planta", EmeraldPrimary, "#10B981"),
    ELECTRIC("electric", "Eléctrico", ElectricGold, "#FACC15"),
    ICE("ice", "Hielo", Color(0xFF67E8F9), "#67E8F9"),
    FIGHTING("fighting", "Lucha", Color(0xFFC2410C), "#C2410C"),
    POISON("poison", "Veneno", Color(0xFFA855F7), "#A855F7"),
    GROUND("ground", "Tierra", Color(0xFFD97706), "#D97706"),
    FLYING("flying", "Volador", Color(0xFF818CF8), "#818CF8"),
    PSYCHIC("psychic", "Psíquico", PsychicViolet, "#EC4899"),
    BUG("bug", "Bicho", Color(0xFF84CC16), "#84CC16"),
    ROCK("rock", "Roca", RockSlate, "#94A3B8"),
    GHOST("ghost", "Fantasma", Color(0xFF6366F1), "#6366F1"),
    DRAGON("dragon", "Dragón", Color(0xFF4F46E5), "#4F46E5"),
    DARK("dark", "Siniestro", DarkUmber, "#475569"),
    STEEL("steel", "Acero", Color(0xFF9CA3AF), "#9CA3AF"),
    FAIRY("fairy", "Hada", Color(0xFFF472B6), "#F472B6");

    companion object {
        fun fromKey(raw: String?): ElementType =
            entries.firstOrNull { it.key == raw } ?: NORMAL
    }
}

enum class MapTheme(val key: String, val label: String, val previewHex: String) {
    EMERALD("emerald", "Pradera", "#66C256"),
    FOREST("forest", "Bosque", "#3E9C48"),
    CAVE("cave", "Cueva", "#6B7785"),
    TOWN("town", "Pueblo", "#72CA60"),
    SNOW("snow", "Nieve", "#DCEEFB"),
    DESERT("desert", "Desierto", "#E2B96E"),
    VOLCANO("volcano", "Volcán", "#7A4236"),
    BEACH("beach", "Playa", "#F2DCA0"),
    SWAMP("swamp", "Pantano", "#4F6B4E"),
    RUINS("ruins", "Ruinas", "#8A8174"),
    NIGHT("night", "Noche", "#2C4246"),
    CUSTOM("custom", "Personalizado", "#34D399");

    companion object {
        fun fromKey(raw: String?): MapTheme =
            entries.firstOrNull { it.key == raw } ?: EMERALD
    }
}

enum class Facing(val key: String, val dx: Int, val dy: Int) {
    DOWN("down", 0, 1),
    UP("up", 0, -1),
    LEFT("left", -1, 0),
    RIGHT("right", 1, 0);

    companion object {
        fun fromKey(raw: String?): Facing =
            entries.firstOrNull { it.key == raw } ?: DOWN
    }
}

enum class TrainerRole(val key: String, val label: String) {
    NPC("npc", "NPC diálogo"),
    HEALER("healer", "Curador"),
    TRAINER("trainer", "Entrenador");

    companion object {
        fun fromKey(raw: String?): TrainerRole =
            entries.firstOrNull { it.key == raw } ?: NPC
    }
}

enum class TileType(val id: Int, val label: String, val walkable: Boolean) {
    GRASS(0, "Césped", true),
    TALL_GRASS(1, "Hierba", true),
    PATH(2, "Camino", true),
    WATER(3, "Agua", false),
    TREE(4, "Árbol", false),
    WALL(5, "Muro", false),
    ROOF(6, "Techo", false),
    DOOR(7, "Puerta", true),
    FLOWER(8, "Flor", true);

    companion object {
        const val CUSTOM_TILE_BASE = 9
        const val CUSTOM_TILE_COUNT = 9

        fun fromId(id: Int): TileType = entries.firstOrNull { it.id == id } ?: GRASS
        fun isCustomTileId(id: Int): Boolean = id in CUSTOM_TILE_BASE until (CUSTOM_TILE_BASE + CUSTOM_TILE_COUNT)
        fun customTileIndex(id: Int): Int = id - CUSTOM_TILE_BASE
        fun customTileIdForIndex(idx: Int): Int = CUSTOM_TILE_BASE + idx.coerceIn(0, CUSTOM_TILE_COUNT - 1)
    }
}

@Keep
@IgnoreExtraProperties
data class GameProject(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val description: String = "",
    val startMapId: String = "map_town",
    val startX: Int = 5,
    val startY: Int = 5,
    val schemaVersion: Int = 1,
    val themeBattleLayouts: Map<String, Map<String, Any>>? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Portal(
    val fromX: Int = 0,
    val fromY: Int = 0,
    val targetMapId: String = "",
    val targetX: Int = 1,
    val targetY: Int = 1
) {
    fun toMap(): Map<String, Any> = mapOf(
        "fromX" to fromX,
        "fromY" to fromY,
        "targetMapId" to targetMapId,
        "targetX" to targetX,
        "targetY" to targetY
    )
}

@Keep
@IgnoreExtraProperties
data class Signpost(
    val x: Int = 0,
    val y: Int = 0,
    val text: String = ""
) {
    fun toMap(): Map<String, Any> = mapOf(
        "x" to x.coerceIn(0, GameMap.MAX_SIZE),
        "y" to y.coerceIn(0, GameMap.MAX_SIZE),
        "text" to text.trim().take(240)
    )
}

@Keep
@IgnoreExtraProperties
data class BattleLayout(
    val enemyX: Float = 0.78f,
    val enemyY: Float = 0.25f,
    val enemyScale: Float = 1.0f,
    val playerX: Float = 0.22f,
    val playerY: Float = 0.56f,
    val playerScale: Float = 1.0f,
    val enemyHudX: Float = 0.26f,
    val enemyHudY: Float = 0.19f,
    val playerHudX: Float = 0.74f,
    val playerHudY: Float = 0.56f
) {
    fun toMap(): Map<String, Any> = mapOf(
        "enemyX" to enemyX.coerceIn(0.05f, 0.95f).toDouble(),
        "enemyY" to enemyY.coerceIn(0.05f, 0.78f).toDouble(),
        "enemyScale" to enemyScale.coerceIn(0.5f, 2.2f).toDouble(),
        "playerX" to playerX.coerceIn(0.05f, 0.95f).toDouble(),
        "playerY" to playerY.coerceIn(0.05f, 0.78f).toDouble(),
        "playerScale" to playerScale.coerceIn(0.5f, 2.2f).toDouble(),
        "enemyHudX" to enemyHudX.coerceIn(0.10f, 0.90f).toDouble(),
        "enemyHudY" to enemyHudY.coerceIn(0.06f, 0.74f).toDouble(),
        "playerHudX" to playerHudX.coerceIn(0.10f, 0.90f).toDouble(),
        "playerHudY" to playerHudY.coerceIn(0.06f, 0.74f).toDouble()
    )

    companion object {
        fun fromMap(raw: Map<String, Any>?): BattleLayout {
            if (raw == null) return BattleLayout()
            fun f(key: String, def: Float): Float = (raw[key] as? Number)?.toFloat() ?: def
            return BattleLayout(
                enemyX = f("enemyX", 0.78f).coerceIn(0.05f, 0.95f),
                enemyY = f("enemyY", 0.25f).coerceIn(0.05f, 0.78f),
                enemyScale = f("enemyScale", 1.0f).coerceIn(0.5f, 2.2f),
                playerX = f("playerX", 0.22f).coerceIn(0.05f, 0.95f),
                playerY = f("playerY", 0.56f).coerceIn(0.05f, 0.78f),
                playerScale = f("playerScale", 1.0f).coerceIn(0.5f, 2.2f),
                enemyHudX = f("enemyHudX", 0.26f).coerceIn(0.10f, 0.90f),
                enemyHudY = f("enemyHudY", 0.19f).coerceIn(0.06f, 0.74f),
                playerHudX = f("playerHudX", 0.74f).coerceIn(0.10f, 0.90f),
                playerHudY = f("playerHudY", 0.56f).coerceIn(0.06f, 0.74f)
            )
        }
    }
}

@Keep
@IgnoreExtraProperties
data class EncounterRule(
    val creatureId: String = "",
    val minLevel: Int = 2,
    val maxLevel: Int = 5,
    val weight: Int = 50,
    val chancePercent: Double? = null,
    val shinyChancePercent: Double = 1.0
) {
    fun effectivePercent(): Double = (chancePercent ?: weight.toDouble()).coerceIn(0.0, 100.0)

    fun toMap(): Map<String, Any> = mapOf(
        "creatureId" to creatureId,
        "minLevel" to minLevel.coerceIn(1, 100),
        "maxLevel" to maxLevel.coerceIn(minLevel.coerceIn(1, 100), 100),
        "weight" to (chancePercent?.toInt() ?: weight).coerceIn(1, 1000),
        "chancePercent" to effectivePercent(),
        "shinyChancePercent" to shinyChancePercent.coerceIn(0.0, 100.0)
    )
}

@Keep
@IgnoreExtraProperties
data class GameMap(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val name: String = "",
    val width: Int = 16,
    val height: Int = 12,
    val theme: String = MapTheme.EMERALD.key,
    val customThemeName: String? = null,
    val customGroundHex: String? = null,
    val groupName: String? = null,
    val encounterRatePercent: Int = 22,
    val tilesCsv: String = "",
    val portals: List<Portal> = emptyList(),
    val signposts: List<Signpost> = emptyList(),
    val encounters: List<EncounterRule> = emptyList(),
    val battleLayout: Map<String, Any>? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun displayThemeLabel(): String =
        if (theme == MapTheme.CUSTOM.key && !customThemeName.isNullOrBlank()) customThemeName
        else MapTheme.fromKey(theme).label

    fun resolvedBattleLayout(projectLayouts: Map<String, Map<String, Any>>? = null): BattleLayout =
        when {
            !battleLayout.isNullOrEmpty() -> BattleLayout.fromMap(battleLayout)
            projectLayouts != null && !projectLayouts[theme].isNullOrEmpty() -> BattleLayout.fromMap(projectLayouts[theme])
            else -> BattleLayout()
        }

    fun tileArray(): IntArray {
        val total = width * height
        if (tilesCsv.isBlank()) return IntArray(total) { 0 }
        val parts = tilesCsv.split(',')
        return IntArray(total) { idx ->
            parts.getOrNull(idx)?.toIntOrNull() ?: 0
        }
    }

    fun tileAt(x: Int, y: Int, array: IntArray = tileArray()): TileType {
        if (x !in 0 until width || y !in 0 until height) return TileType.TREE
        return TileType.fromId(array[y * width + x])
    }

    companion object {
        const val MIN_SIZE = 6
        const val MAX_SIZE = 64

        fun encodeTiles(tiles: IntArray): String = tiles.joinToString(",")

        fun resizeTiles(src: IntArray, srcW: Int, srcH: Int, dstW: Int, dstH: Int): IntArray {
            val out = IntArray(dstW * dstH) { 0 }
            val copyW = minOf(srcW, dstW)
            val copyH = minOf(srcH, dstH)
            for (y in 0 until copyH) {
                for (x in 0 until copyW) {
                    out[y * dstW + x] = src[y * srcW + x]
                }
            }
            return out
        }
    }
}

@Keep
@IgnoreExtraProperties
data class MoveData(
    val name: String = "Placaje",
    val elementType: String = ElementType.NORMAL.key,
    val power: Int = 35,
    val accuracy: Int = 95,
    val pp: Int = 15
) {
    fun toMap(): Map<String, Any> = mapOf(
        "name" to name.take(28),
        "elementType" to elementType,
        "power" to power.coerceIn(5, 250),
        "accuracy" to accuracy.coerceIn(1, 100),
        "pp" to pp.coerceIn(1, 99)
    )
}

@Keep
@IgnoreExtraProperties
data class Creature(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val name: String = "",
    val elementType: String = ElementType.GRASS.key,
    val hp: Int = 45,
    val attack: Int = 48,
    val defense: Int = 44,
    val speed: Int = 45,
    val moves: List<MoveData> = listOf(MoveData()),
    val frontSpriteBase64: String? = null,
    val backSpriteBase64: String? = null,
    val followSpriteBase64: String? = null,
    val followWalkSpriteBase64: String? = null,
    val silhouetteId: Int = 0,
    val accentColorHex: String = "#10B981",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun maxHpAtLevel(level: Int): Int =
        (((2 * hp * level) / 100) + level + 10).coerceAtLeast(12)

    fun statAtLevel(base: Int, level: Int): Int =
        (((2 * base * level) / 100) + 5).coerceAtLeast(5)
}

@Keep
@IgnoreExtraProperties
data class TrainerPartyMember(
    val creatureId: String = "",
    val level: Int = 3
) {
    fun toMap(): Map<String, Any> = mapOf(
        "creatureId" to creatureId,
        "level" to level.coerceIn(1, 100)
    )
}

@Keep
@IgnoreExtraProperties
data class Trainer(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val name: String = "",
    val role: String = TrainerRole.NPC.key,
    val mapId: String = "",
    val posX: Int = 4,
    val posY: Int = 4,
    val facing: String = Facing.DOWN.key,
    val spriteStyle: Int = 0,
    val dialogIntro: String = "¡Hola! Buena suerte en tu viaje.",
    val dialogAfter: String = "¡Increíble combate!",
    val party: List<TrainerPartyMember> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PartyMember(
    val creatureId: String = "",
    val nickname: String = "",
    val level: Int = 5,
    val xp: Int = 0,
    val currentHp: Int = 22,
    val maxHp: Int = 22,
    val isShiny: Boolean = false
) {
    fun toMap(): Map<String, Any> = mapOf(
        "creatureId" to creatureId,
        "nickname" to nickname.take(40),
        "level" to level.coerceIn(1, 100),
        "xp" to xp.coerceAtLeast(0),
        "currentHp" to currentHp.coerceIn(0, maxHp.coerceAtLeast(1)),
        "maxHp" to maxHp.coerceAtLeast(1),
        "isShiny" to isShiny
    )
}

@Keep
@IgnoreExtraProperties
data class SaveSlot(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val slotName: String = "Partida 1",
    val currentMapId: String = "",
    val playerX: Int = 5,
    val playerY: Int = 5,
    val facing: String = Facing.DOWN.key,
    val party: List<PartyMember> = emptyList(),
    val defeatedTrainerIds: List<String> = emptyList(),
    val potions: Int = 5,
    val spheres: Int = 10,
    val badges: Int = 0,
    val playSeconds: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SpriteAsset(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val category: String = SpriteAssetSlots.CATEGORY_TILE,
    val label: String = "",
    val spriteBase64: String = "",
    val walkable: Boolean? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class SpriteSlotSpec(
    val id: String,
    val category: String,
    val label: String,
    val description: String,
    val tileType: TileType? = null,
    val characterStyleId: Int? = null,
    val customTileIndex: Int? = null,
    val defaultWalkable: Boolean = false
)

object SpriteAssetSlots {
    const val CATEGORY_TILE = "tile"
    const val CATEGORY_CUSTOM_TILE = "custom_tile"
    const val CATEGORY_PLAYER = "player"
    const val CATEGORY_NPC = "npc"
    const val CATEGORY_ANIM = "anim"
    const val CATEGORY_BATTLE_BG = "battle_bg"
    const val CATEGORY_SHINY = "shiny"

    fun tileAssetId(tileType: TileType): String = "tile_${tileType.id}"
    fun customTileAssetId(idx: Int): String = "custom_tile_${idx.coerceIn(0, TileType.CUSTOM_TILE_COUNT - 1)}"
    fun battleBgMapAssetId(mapId: String): String = "battle_bg_map_${mapId}"
    fun battleBgThemeAssetId(themeKey: String): String = "battle_bg_theme_${themeKey}"
    fun shinyFrontAssetId(creatureId: String): String = "shiny_front_${creatureId}"
    fun shinyBackAssetId(creatureId: String): String = "shiny_back_${creatureId}"
    const val PLAYER_ASSET_ID = "player"
    const val PLAYER_WALK_1_ID = "player_walk_1"
    const val PLAYER_WALK_2_ID = "player_walk_2"
    const val PLAYER_THROW_1_ID = "player_throw_1"
    const val PLAYER_THROW_2_ID = "player_throw_2"
    const val PLAYER_THROW_3_ID = "player_throw_3"

    fun npcAssetId(styleId: Int): String = "npc_${styleId.coerceIn(0, 5)}"

    val tileSlots: List<SpriteSlotSpec> = listOf(
        SpriteSlotSpec(tileAssetId(TileType.GRASS), CATEGORY_TILE, "Césped", "Suelo base del mapa", tileType = TileType.GRASS),
        SpriteSlotSpec(tileAssetId(TileType.TALL_GRASS), CATEGORY_TILE, "Hierba alta", "Zona de encuentros salvajes", tileType = TileType.TALL_GRASS),
        SpriteSlotSpec(tileAssetId(TileType.PATH), CATEGORY_TILE, "Camino", "Sendero de tierra y piedras", tileType = TileType.PATH),
        SpriteSlotSpec(tileAssetId(TileType.WATER), CATEGORY_TILE, "Agua", "Lago o río animado", tileType = TileType.WATER),
        SpriteSlotSpec(tileAssetId(TileType.TREE), CATEGORY_TILE, "Árbol", "Árbol de copa frondosa", tileType = TileType.TREE),
        SpriteSlotSpec(tileAssetId(TileType.WALL), CATEGORY_TILE, "Muro", "Pared y ventana de casa", tileType = TileType.WALL),
        SpriteSlotSpec(tileAssetId(TileType.ROOF), CATEGORY_TILE, "Techo", "Tejado estilo retro", tileType = TileType.ROOF),
        SpriteSlotSpec(tileAssetId(TileType.DOOR), CATEGORY_TILE, "Puerta", "Entrada / portal", tileType = TileType.DOOR),
        SpriteSlotSpec(tileAssetId(TileType.FLOWER), CATEGORY_TILE, "Flor", "Flores decorativas", tileType = TileType.FLOWER)
    )

    val customTileSlots: List<SpriteSlotSpec> = (0 until TileType.CUSTOM_TILE_COUNT).map { idx ->
        SpriteSlotSpec(
            id = customTileAssetId(idx),
            category = CATEGORY_CUSTOM_TILE,
            label = "Objeto ${idx + 1}",
            description = "Tile / decoración personalizada para el mapa",
            customTileIndex = idx,
            defaultWalkable = idx % 2 == 1
        )
    }

    val playerSlot: SpriteSlotSpec = SpriteSlotSpec(
        id = PLAYER_ASSET_ID,
        category = CATEGORY_PLAYER,
        label = "Protagonista (Sprite 1)",
        description = "Quieto / base al caminar",
        characterStyleId = 0
    )

    val playerWalkSlots: List<SpriteSlotSpec> = listOf(
        playerSlot,
        SpriteSlotSpec(
            id = PLAYER_WALK_1_ID,
            category = CATEGORY_ANIM,
            label = "Caminar — Sprite 2",
            description = "Paso izquierdo al avanzar",
            characterStyleId = 0
        ),
        SpriteSlotSpec(
            id = PLAYER_WALK_2_ID,
            category = CATEGORY_ANIM,
            label = "Caminar — Sprite 3",
            description = "Paso derecho al avanzar",
            characterStyleId = 0
        )
    )

    val battleThrowSlots: List<SpriteSlotSpec> = listOf(
        SpriteSlotSpec(
            id = PLAYER_THROW_1_ID,
            category = CATEGORY_ANIM,
            label = "Pelea — Sprite 1",
            description = "Pose inicial antes de lanzar esfera",
            characterStyleId = 0
        ),
        SpriteSlotSpec(
            id = PLAYER_THROW_2_ID,
            category = CATEGORY_ANIM,
            label = "Pelea — Sprite 2",
            description = "Preparando el brazo con la esfera",
            characterStyleId = 0
        ),
        SpriteSlotSpec(
            id = PLAYER_THROW_3_ID,
            category = CATEGORY_ANIM,
            label = "Pelea — Sprite 3",
            description = "Momento de lanzar la esfera",
            characterStyleId = 0
        )
    )

    val npcSlots: List<SpriteSlotSpec> = listOf(
        SpriteSlotSpec(npcAssetId(0), CATEGORY_NPC, "Vecino verde", "Estilo 0 · Guía o héroe", characterStyleId = 0),
        SpriteSlotSpec(npcAssetId(1), CATEGORY_NPC, "Rival carmesí", "Estilo 1 · Entrenador rival", characterStyleId = 1),
        SpriteSlotSpec(npcAssetId(2), CATEGORY_NPC, "Curadora", "Estilo 2 · Centro de salud", characterStyleId = 2),
        SpriteSlotSpec(npcAssetId(3), CATEGORY_NPC, "Explorador", "Estilo 3 · Entrenador azul", characterStyleId = 3),
        SpriteSlotSpec(npcAssetId(4), CATEGORY_NPC, "Guía ámbar", "Estilo 4 · Sabio o alcalde", characterStyleId = 4),
        SpriteSlotSpec(npcAssetId(5), CATEGORY_NPC, "Especialista", "Estilo 5 · Rival violeta", characterStyleId = 5)
    )
}

fun parseHexColor(hex: String?, fallback: Color = AmberAccent): Color {
    if (hex.isNullOrBlank()) return fallback
    return try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: Exception) {
        fallback
    }
}

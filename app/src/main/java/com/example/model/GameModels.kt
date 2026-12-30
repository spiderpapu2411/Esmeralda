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
    GRASS("grass", "Planta", EmeraldPrimary, "#10B981"),
    FIRE("fire", "Fuego", BattleRed, "#EF4444"),
    WATER("water", "Agua", WaterBlue, "#3B82F6"),
    ELECTRIC("electric", "Eléctrico", ElectricGold, "#FACC15"),
    ROCK("rock", "Roca", RockSlate, "#94A3B8"),
    PSYCHIC("psychic", "Psíquico", PsychicViolet, "#8B5CF6"),
    NORMAL("normal", "Normal", Color(0xFFA8A29E), "#A8A29E"),
    DARK("dark", "Siniestro", DarkUmber, "#475569");

    companion object {
        fun fromKey(raw: String?): ElementType =
            entries.firstOrNull { it.key == raw } ?: NORMAL
    }
}

enum class MapTheme(val key: String, val label: String) {
    EMERALD("emerald", "Pradera"),
    FOREST("forest", "Bosque"),
    CAVE("cave", "Cueva"),
    TOWN("town", "Pueblo");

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
        fun fromId(id: Int): TileType = entries.firstOrNull { it.id == id } ?: GRASS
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
data class EncounterRule(
    val creatureId: String = "",
    val minLevel: Int = 2,
    val maxLevel: Int = 5,
    val weight: Int = 50
) {
    fun toMap(): Map<String, Any> = mapOf(
        "creatureId" to creatureId,
        "minLevel" to minLevel,
        "maxLevel" to maxLevel,
        "weight" to weight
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
    val tilesCsv: String = "",
    val portals: List<Portal> = emptyList(),
    val encounters: List<EncounterRule> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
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
        fun encodeTiles(tiles: IntArray): String = tiles.joinToString(",")
    }
}

@Keep
@IgnoreExtraProperties
data class MoveData(
    val name: String = "Placaje",
    val elementType: String = ElementType.NORMAL.key,
    val power: Int = 35,
    val accuracy: Int = 95
) {
    fun toMap(): Map<String, Any> = mapOf(
        "name" to name.take(28),
        "elementType" to elementType,
        "power" to power.coerceIn(5, 180),
        "accuracy" to accuracy.coerceIn(30, 100)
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
    val maxHp: Int = 22
) {
    fun toMap(): Map<String, Any> = mapOf(
        "creatureId" to creatureId,
        "nickname" to nickname.take(40),
        "level" to level.coerceIn(1, 100),
        "xp" to xp.coerceAtLeast(0),
        "currentHp" to currentHp.coerceIn(0, maxHp.coerceAtLeast(1)),
        "maxHp" to maxHp.coerceAtLeast(1)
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

fun parseHexColor(hex: String?, fallback: Color = AmberAccent): Color {
    if (hex.isNullOrBlank()) return fallback
    return try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: Exception) {
        fallback
    }
}

package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.GameRepository
import com.example.engine.BattleEngine
import com.example.model.Creature
import com.example.model.Facing
import com.example.model.GameMap
import com.example.model.GameProject
import com.example.model.MoveData
import com.example.model.PartyMember
import com.example.model.SaveSlot
import com.example.model.TileType
import com.example.model.Trainer
import com.example.model.TrainerRole
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

enum class BattleMenuMode { MAIN, MOVES, PARTY, BAG }

data class BattleState(
    val isWild: Boolean,
    val trainer: Trainer? = null,
    val enemyQueue: List<Pair<Creature, Int>> = emptyList(),
    val enemyIndex: Int = 0,
    val enemyHp: Int = 10,
    val enemyMaxHp: Int = 10,
    val playerIndex: Int = 0,
    val menuMode: BattleMenuMode = BattleMenuMode.MAIN,
    val message: String = "",
    val locked: Boolean = false,
    val movePpUsed: Map<String, Int> = emptyMap(),
    val enemyIsShiny: Boolean = false
) {
    val currentEnemy: Pair<Creature, Int>? get() = enemyQueue.getOrNull(enemyIndex)
    fun remainingPp(playerIdx: Int, moveIdx: Int, maxPp: Int): Int =
        (maxPp - (movePpUsed["${playerIdx}_$moveIdx"] ?: 0)).coerceAtLeast(0)
}

data class GameSessionState(
    val projectId: String = "",
    val saveId: String = "",
    val maps: Map<String, GameMap> = emptyMap(),
    val creatures: Map<String, Creature> = emptyMap(),
    val trainers: List<Trainer> = emptyList(),
    val customAssets: Map<String, String> = emptyMap(),
    val customTileWalkable: Map<Int, Boolean> = emptyMap(),
    val projectThemeBattleLayouts: Map<String, Map<String, Any>>? = null,
    val currentMapId: String = "",
    val playerX: Int = 5,
    val playerY: Int = 5,
    val prevPlayerX: Int = 5,
    val prevPlayerY: Int = 5,
    val prevFacing: Facing = Facing.DOWN,
    val followEnabled: Boolean = true,
    val facing: Facing = Facing.DOWN,
    val stepPhase: Int = 0,
    val stepCount: Int = 0,
    val party: List<PartyMember> = emptyList(),
    val defeatedTrainerIds: Set<String> = emptySet(),
    val potions: Int = 5,
    val spheres: Int = 10,
    val badges: Int = 0,
    val activeDialog: List<String> = emptyList(),
    val pendingTrainerBattle: Trainer? = null,
    val battle: BattleState? = null,
    val menuOpen: Boolean = false,
    val partyViewerOpen: Boolean = false,
    val toast: String? = null,
    val isSaving: Boolean = false,
    val startTimeMs: Long = System.currentTimeMillis(),
    val basePlaySeconds: Int = 0
) {
    val currentMap: GameMap? get() = maps[currentMapId]
    val activePartyMember: PartyMember?
        get() = party.firstOrNull { it.currentHp > 0 } ?: party.firstOrNull()
}

class GameEngineViewModel(private val repository: GameRepository) : ViewModel() {

    private val _state = MutableStateFlow(GameSessionState())
    val state: StateFlow<GameSessionState> = _state.asStateFlow()

    fun startSession(
        project: GameProject,
        maps: List<GameMap>,
        creatures: List<Creature>,
        trainers: List<Trainer>,
        customAssets: Map<String, String> = emptyMap(),
        customTileWalkable: Map<Int, Boolean> = emptyMap(),
        loadSave: SaveSlot?
    ) {
        val mapById = maps.associateBy { it.id }
        val creatureById = creatures.associateBy { it.id }
        val initialMapId = loadSave?.currentMapId?.takeIf { mapById.containsKey(it) }
            ?: project.startMapId.takeIf { mapById.containsKey(it) }
            ?: maps.firstOrNull()?.id.orEmpty()

        val initialParty = if (loadSave != null && loadSave.party.isNotEmpty()) {
            loadSave.party
        } else {
            val starter = creatures.firstOrNull()
            if (starter != null) {
                val maxHp = starter.maxHpAtLevel(5)
                listOf(
                    PartyMember(
                        creatureId = starter.id,
                        nickname = starter.name,
                        level = 5,
                        xp = 0,
                        currentHp = maxHp,
                        maxHp = maxHp
                    )
                )
            } else {
                emptyList()
            }
        }

        val startX = loadSave?.playerX ?: project.startX
        val startY = loadSave?.playerY ?: project.startY
        val clampedMap = mapById[initialMapId]
        val safeX = if (clampedMap != null) startX.coerceIn(1, (clampedMap.width - 2).coerceAtLeast(1)) else startX
        val safeY = if (clampedMap != null) startY.coerceIn(1, (clampedMap.height - 2).coerceAtLeast(1)) else startY
        val startFacing = Facing.fromKey(loadSave?.facing)
        val followerX = (safeX - startFacing.dx).coerceIn(0, ((clampedMap?.width ?: 16) - 1).coerceAtLeast(0))
        val followerY = (safeY - startFacing.dy).coerceIn(0, ((clampedMap?.height ?: 12) - 1).coerceAtLeast(0))

        _state.value = GameSessionState(
            projectId = project.id,
            saveId = loadSave?.id.orEmpty(),
            maps = mapById,
            creatures = creatureById,
            trainers = trainers,
            customAssets = customAssets,
            customTileWalkable = customTileWalkable,
            projectThemeBattleLayouts = project.themeBattleLayouts,
            currentMapId = initialMapId,
            playerX = safeX,
            playerY = safeY,
            prevPlayerX = followerX,
            prevPlayerY = followerY,
            prevFacing = startFacing,
            followEnabled = true,
            facing = startFacing,
            party = initialParty,
            defeatedTrainerIds = loadSave?.defeatedTrainerIds?.toSet() ?: emptySet(),
            potions = loadSave?.potions ?: 5,
            spheres = loadSave?.spheres ?: 10,
            badges = loadSave?.badges ?: 0,
            basePlaySeconds = loadSave?.playSeconds ?: 0,
            startTimeMs = System.currentTimeMillis()
        )
    }

    fun toggleFollowCreature() {
        _state.update {
            val next = !it.followEnabled
            it.copy(
                followEnabled = next,
                toast = if (next) "Tu criatura te seguirá" else "Criatura guardada"
            )
        }
    }

    fun step(direction: Facing) {
        val current = _state.value
        if (current.battle != null || current.activeDialog.isNotEmpty() || current.menuOpen) return
        val map = current.currentMap ?: return
        val nx = current.playerX + direction.dx
        val ny = current.playerY + direction.dy

        // Check trainer & signpost collision
        val blockingTrainer = current.trainers.firstOrNull {
            it.mapId == map.id && it.posX == nx && it.posY == ny
        }
        val blockingSignpost = map.signposts.firstOrNull { it.x == nx && it.y == ny }
        val tilesArr = map.tileArray()
        val rawTileId = if (nx in 0 until map.width && ny in 0 until map.height) {
            tilesArr[ny * map.width + nx]
        } else TileType.TREE.id
        val isWalkable = if (TileType.isCustomTileId(rawTileId)) {
            current.customTileWalkable[rawTileId] ?: false
        } else {
            TileType.fromId(rawTileId).walkable
        }
        val tile = TileType.fromId(rawTileId)

        if (!isWalkable || blockingTrainer != null || blockingSignpost != null) {
            _state.update { it.copy(facing = direction) }
            return
        }

        // Check portal transition
        val portal = map.portals.firstOrNull { it.fromX == nx && it.fromY == ny }
        if (portal != null && current.maps.containsKey(portal.targetMapId)) {
            val destMap = current.maps[portal.targetMapId]!!
            val dx = portal.targetX.coerceIn(0, destMap.width - 1)
            val dy = portal.targetY.coerceIn(0, destMap.height - 1)
            _state.update {
                it.copy(
                    currentMapId = portal.targetMapId,
                    playerX = dx,
                    playerY = dy,
                    prevPlayerX = dx,
                    prevPlayerY = dy,
                    prevFacing = direction,
                    facing = direction,
                    stepPhase = (it.stepPhase + 1) % 2,
                    stepCount = it.stepCount + 1,
                    toast = "→ ${destMap.name}"
                )
            }
            return
        }

        _state.update {
            it.copy(
                prevPlayerX = it.playerX,
                prevPlayerY = it.playerY,
                prevFacing = it.facing,
                playerX = nx,
                playerY = ny,
                facing = direction,
                stepPhase = (it.stepPhase + 1) % 2,
                stepCount = it.stepCount + 1,
                toast = null
            )
        }

        // Tall grass wild encounter roll using configurable map percentage (0..100%)
        val stepChance = (map.encounterRatePercent.coerceIn(0, 100) / 100f)
        if (!TileType.isCustomTileId(rawTileId) && tile == TileType.TALL_GRASS && map.encounters.isNotEmpty() && current.party.any { it.currentHp > 0 }) {
            if (stepChance > 0f && Random.nextFloat() < stepChance) {
                triggerWildEncounter(map)
            }
        }
    }

    fun pressA() {
        val current = _state.value
        if (current.activeDialog.isNotEmpty()) {
            val remaining = current.activeDialog.drop(1)
            val pending = current.pendingTrainerBattle
            _state.update { it.copy(activeDialog = remaining, pendingTrainerBattle = if (remaining.isEmpty()) null else pending) }
            if (remaining.isEmpty() && pending != null) {
                startTrainerBattle(pending)
            }
            return
        }
        if (current.battle != null || current.menuOpen) return

        val tx = current.playerX + current.facing.dx
        val ty = current.playerY + current.facing.dy
        // Check interactive signposts first
        val signpost = current.currentMap?.signposts?.firstOrNull { it.x == tx && it.y == ty }
        if (signpost != null && signpost.text.isNotBlank()) {
            _state.update { it.copy(activeDialog = listOf(signpost.text)) }
            return
        }
        val npc = current.trainers.firstOrNull {
            it.mapId == current.currentMapId && it.posX == tx && it.posY == ty
        } ?: return

        when (TrainerRole.fromKey(npc.role)) {
            TrainerRole.HEALER -> {
                val healed = current.party.map { it.copy(currentHp = it.maxHp) }
                _state.update {
                    it.copy(
                        party = healed,
                        potions = maxOf(it.potions, 5),
                        activeDialog = listOf(npc.dialogIntro.ifBlank { "¡Equipo curado!" }, npc.dialogAfter.ifBlank { "¡Suerte!" })
                    )
                }
            }
            TrainerRole.NPC -> {
                val line = if (current.stepPhase == 0) npc.dialogIntro else npc.dialogAfter.ifBlank { npc.dialogIntro }
                _state.update { it.copy(activeDialog = listOf("${npc.name}: $line")) }
            }
            TrainerRole.TRAINER -> {
                if (current.defeatedTrainerIds.contains(npc.id)) {
                    _state.update { it.copy(activeDialog = listOf("${npc.name}: ${npc.dialogAfter.ifBlank { "¡Ya me venciste!" }}")) }
                } else {
                    _state.update {
                        it.copy(
                            activeDialog = listOf("${npc.name}: ${npc.dialogIntro.ifBlank { "¡Vamos a combatir!" }}"),
                            pendingTrainerBattle = npc
                        )
                    }
                }
            }
        }
    }

    fun pressB() {
        val current = _state.value
        when {
            current.partyViewerOpen -> _state.update { it.copy(partyViewerOpen = false) }
            current.menuOpen -> _state.update { it.copy(menuOpen = false) }
            current.battle != null && current.battle.menuMode != BattleMenuMode.MAIN && !current.battle.locked -> {
                _state.update { it.copy(battle = current.battle.copy(menuMode = BattleMenuMode.MAIN)) }
            }
            current.activeDialog.isNotEmpty() -> pressA()
        }
    }

    fun toggleMenu() {
        if (_state.value.battle != null) return
        _state.update { it.copy(menuOpen = !it.menuOpen, partyViewerOpen = false) }
    }

    fun togglePartyViewer() {
        _state.update { it.copy(partyViewerOpen = !it.partyViewerOpen) }
    }

    fun clearToast() {
        _state.update { it.copy(toast = null) }
    }

    private fun triggerWildEncounter(map: GameMap) {
        val current = _state.value
        val activeRules = map.encounters.filter { it.effectivePercent() > 0.0 }
        if (activeRules.isEmpty()) return
        val totalChance = activeRules.sumOf { it.effectivePercent() }
        if (totalChance <= 0.0) return
        var pick = Random.nextDouble() * totalChance
        val rule = activeRules.firstOrNull {
            pick -= it.effectivePercent()
            pick <= 0.0
        } ?: activeRules.first()
        val creature = current.creatures[rule.creatureId] ?: return
        val lvl = Random.nextInt(rule.minLevel.coerceAtLeast(1), rule.maxLevel.coerceAtLeast(rule.minLevel) + 1)
        val maxHp = creature.maxHpAtLevel(lvl)
        val activeIdx = current.party.indexOfFirst { it.currentHp > 0 }.coerceAtLeast(0)
        val isShiny = rule.shinyChancePercent > 0.0 && (Random.nextDouble() * 100.0) < rule.shinyChancePercent

        _state.update {
            it.copy(
                battle = BattleState(
                    isWild = true,
                    enemyQueue = listOf(creature to lvl),
                    enemyIndex = 0,
                    enemyHp = maxHp,
                    enemyMaxHp = maxHp,
                    playerIndex = activeIdx,
                    enemyIsShiny = isShiny,
                    message = if (isShiny) {
                        "¡Un ${creature.name} ✨ SHINY salvaje (Nv.$lvl) apareció!"
                    } else {
                        "¡Un ${creature.name} salvaje (Nv.$lvl) apareció!"
                    }
                )
            )
        }
    }

    private fun startTrainerBattle(trainer: Trainer) {
        val current = _state.value
        val queue = trainer.party.mapNotNull { member ->
            current.creatures[member.creatureId]?.let { it to member.level.coerceAtLeast(1) }
        }
        if (queue.isEmpty()) {
            _state.update {
                it.copy(
                    defeatedTrainerIds = it.defeatedTrainerIds + trainer.id,
                    activeDialog = listOf("${trainer.name}: ¡Ups! Aún no tengo equipo listo.")
                )
            }
            return
        }
        val (first, lvl) = queue.first()
        val maxHp = first.maxHpAtLevel(lvl)
        val activeIdx = current.party.indexOfFirst { it.currentHp > 0 }.coerceAtLeast(0)
        _state.update {
            it.copy(
                battle = BattleState(
                    isWild = false,
                    trainer = trainer,
                    enemyQueue = queue,
                    enemyIndex = 0,
                    enemyHp = maxHp,
                    enemyMaxHp = maxHp,
                    playerIndex = activeIdx,
                    message = "¡${trainer.name} envía a ${first.name} (Nv.$lvl)!"
                )
            )
        }
    }

    fun setBattleMenu(mode: BattleMenuMode) {
        val b = _state.value.battle ?: return
        if (b.locked) return
        _state.update { it.copy(battle = b.copy(menuMode = mode)) }
    }

    fun useMove(move: MoveData, moveIndex: Int = -1) {
        val current = _state.value
        val b = current.battle ?: return
        if (b.locked) return
        val playerMember = current.party.getOrNull(b.playerIndex) ?: return
        val playerCreature = current.creatures[playerMember.creatureId] ?: return
        val (enemyCreature, enemyLevel) = b.currentEnemy ?: return
        val maxPp = move.pp.coerceIn(1, 99)
        val ppKey = if (moveIndex >= 0) "${b.playerIndex}_$moveIndex" else null
        if (ppKey != null && b.remainingPp(b.playerIndex, moveIndex, maxPp) <= 0) {
            _state.update { it.copy(battle = b.copy(message = "¡Sin PP para ${move.name}!")) }
            return
        }
        val nextPpUsed = if (ppKey != null) {
            b.movePpUsed + (ppKey to ((b.movePpUsed[ppKey] ?: 0) + 1))
        } else b.movePpUsed

        viewModelScope.launch {
            _state.update { it.copy(battle = b.copy(locked = true, menuMode = BattleMenuMode.MAIN, movePpUsed = nextPpUsed)) }
            val playerHit = BattleEngine.calculateAttack(
                playerCreature, playerMember.level, enemyCreature, enemyLevel, move
            )
            val newEnemyHp = (b.enemyHp - playerHit.damage).coerceAtLeast(0)
            _state.update {
                it.copy(battle = it.battle?.copy(enemyHp = newEnemyHp, message = playerHit.message))
            }
            delay(1000)

            if (newEnemyHp <= 0) {
                handleEnemyDefeated(enemyCreature, enemyLevel)
                return@launch
            }
            performEnemyTurn()
        }
    }

    fun usePotion() {
        val current = _state.value
        val b = current.battle ?: return
        if (b.locked || current.potions <= 0) return
        val member = current.party.getOrNull(b.playerIndex) ?: return
        val healedHp = (member.currentHp + (member.maxHp / 2).coerceAtLeast(15)).coerceAtMost(member.maxHp)
        val newParty = current.party.toMutableList().apply { set(b.playerIndex, member.copy(currentHp = healedHp)) }
        viewModelScope.launch {
            _state.update {
                it.copy(
                    party = newParty,
                    potions = it.potions - 1,
                    battle = b.copy(locked = true, menuMode = BattleMenuMode.MAIN, message = "¡Poción usada! ${member.nickname} recuperó PS.")
                )
            }
            delay(950)
            performEnemyTurn()
        }
    }

    fun throwSphere() {
        val current = _state.value
        val b = current.battle ?: return
        if (b.locked) return
        if (!b.isWild) {
            _state.update { it.copy(battle = b.copy(menuMode = BattleMenuMode.MAIN, message = "¡No puedes capturar en batalla de entrenador!")) }
            return
        }
        if (current.spheres <= 0) {
            _state.update { it.copy(battle = b.copy(menuMode = BattleMenuMode.MAIN, message = "¡No te quedan esferas!")) }
            return
        }
        val (enemyCreature, enemyLevel) = b.currentEnemy ?: return
        viewModelScope.launch {
            _state.update {
                it.copy(
                    spheres = it.spheres - 1,
                    battle = b.copy(locked = true, menuMode = BattleMenuMode.MAIN, message = "Lanzando esfera de captura...")
                )
            }
            delay(950)
            val caught = BattleEngine.attemptCapture(b.enemyHp, b.enemyMaxHp)
            if (caught) {
                val newMember = PartyMember(
                    creatureId = enemyCreature.id,
                    nickname = enemyCreature.name,
                    level = enemyLevel,
                    xp = 0,
                    currentHp = b.enemyHp.coerceAtLeast(1),
                    maxHp = b.enemyMaxHp,
                    isShiny = b.enemyIsShiny
                )
                val updatedParty = if (current.party.size < 6) current.party + newMember else current.party
                val extraMsg = if (current.party.size >= 6) " (Tu equipo ya tiene 6)." else " ¡Se unió a tu equipo!"
                _state.update {
                    it.copy(
                        party = updatedParty,
                        battle = it.battle?.copy(message = "¡Atrapaste a ${enemyCreature.name}!$extraMsg")
                    )
                }
                delay(1200)
                _state.update { it.copy(battle = null, toast = "¡${enemyCreature.name} capturado!") }
            } else {
                _state.update { it.copy(battle = it.battle?.copy(message = "¡Casi! ${enemyCreature.name} escapó de la esfera.")) }
                delay(900)
                performEnemyTurn()
            }
        }
    }

    fun switchCreature(index: Int) {
        val current = _state.value
        val b = current.battle ?: return
        if (b.locked || index == b.playerIndex) return
        val target = current.party.getOrNull(index) ?: return
        if (target.currentHp <= 0) return
        viewModelScope.launch {
            _state.update {
                it.copy(battle = b.copy(playerIndex = index, locked = true, menuMode = BattleMenuMode.MAIN, message = "¡Adelante, ${target.nickname}!"))
            }
            delay(850)
            performEnemyTurn()
        }
    }

    fun flee() {
        val b = _state.value.battle ?: return
        if (b.locked) return
        if (!b.isWild) {
            _state.update { it.copy(battle = b.copy(message = "¡No puedes huir de un entrenador!")) }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(battle = b.copy(locked = true, message = "¡Escapaste sin problemas!")) }
            delay(700)
            _state.update { it.copy(battle = null) }
        }
    }

    private suspend fun handleEnemyDefeated(enemyCreature: Creature, enemyLevel: Int) {
        val current = _state.value
        val b = current.battle ?: return
        val playerMember = current.party.getOrNull(b.playerIndex)
        val playerCreature = playerMember?.let { current.creatures[it.creatureId] }
        val xpGain = (enemyLevel * 14).coerceAtLeast(15)
        var lvlMsg = ""
        val updatedParty = if (playerMember != null && playerCreature != null) {
            val (grown, leveledUp) = BattleEngine.grantXp(playerMember, playerCreature, xpGain)
            if (leveledUp) lvlMsg = " ¡${grown.nickname} subió al Nv.${grown.level}!"
            current.party.toMutableList().apply { set(b.playerIndex, grown) }
        } else current.party

        _state.update {
            it.copy(
                party = updatedParty,
                battle = it.battle?.copy(message = "¡${enemyCreature.name} fue derrotado! +$xpGain XP.$lvlMsg")
            )
        }
        delay(1200)

        val nextIdx = b.enemyIndex + 1
        if (nextIdx < b.enemyQueue.size) {
            val (nextCreature, nextLvl) = b.enemyQueue[nextIdx]
            val nextMaxHp = nextCreature.maxHpAtLevel(nextLvl)
            _state.update {
                it.copy(
                    battle = it.battle?.copy(
                        enemyIndex = nextIdx,
                        enemyHp = nextMaxHp,
                        enemyMaxHp = nextMaxHp,
                        locked = false,
                        message = "¡Entra ${nextCreature.name} (Nv.$nextLvl)!"
                    )
                )
            }
        } else {
            val trainer = b.trainer
            _state.update {
                it.copy(
                    battle = null,
                    defeatedTrainerIds = if (trainer != null) it.defeatedTrainerIds + trainer.id else it.defeatedTrainerIds,
                    badges = if (trainer != null && !it.defeatedTrainerIds.contains(trainer.id)) (it.badges + 1).coerceAtMost(16) else it.badges,
                    toast = if (trainer != null) "¡Venciste a ${trainer.name}!" else "¡Victoria!"
                )
            }
        }
    }

    private suspend fun performEnemyTurn() {
        val current = _state.value
        val b = current.battle ?: return
        val (enemyCreature, enemyLevel) = b.currentEnemy ?: return
        val playerMember = current.party.getOrNull(b.playerIndex) ?: return
        val playerCreature = current.creatures[playerMember.creatureId] ?: return
        val enemyMove = enemyCreature.moves.randomOrNull() ?: MoveData()

        val enemyHit = BattleEngine.calculateAttack(
            enemyCreature, enemyLevel, playerCreature, playerMember.level, enemyMove
        )
        val newPlayerHp = (playerMember.currentHp - enemyHit.damage).coerceAtLeast(0)
        val updatedParty = current.party.toMutableList().apply {
            set(b.playerIndex, playerMember.copy(currentHp = newPlayerHp))
        }
        _state.update {
            it.copy(
                party = updatedParty,
                battle = it.battle?.copy(message = "Rival: ${enemyHit.message}")
            )
        }
        delay(1000)

        if (newPlayerHp <= 0) {
            val nextAlive = updatedParty.indexOfFirst { it.currentHp > 0 }
            if (nextAlive >= 0) {
                val next = updatedParty[nextAlive]
                _state.update {
                    it.copy(
                        battle = it.battle?.copy(
                            playerIndex = nextAlive,
                            locked = false,
                            message = "¡${playerMember.nickname} cayó! ¡Sale ${next.nickname}!"
                        )
                    )
                }
            } else {
                // Heal team and return gracefully
                val restored = updatedParty.map { it.copy(currentHp = it.maxHp) }
                _state.update {
                    it.copy(
                        party = restored,
                        battle = it.battle?.copy(message = "Tu equipo se agotó. ¡Recuperados para seguir!")
                    )
                }
                delay(1200)
                _state.update { it.copy(battle = null, toast = "Equipo recuperado") }
            }
        } else {
            _state.update {
                it.copy(
                    battle = it.battle?.copy(
                        locked = false,
                        message = "¿Qué hará ${playerMember.nickname}?"
                    )
                )
            }
        }
    }

    fun saveToCloud(slotName: String = "Partida Nube") {
        val current = _state.value
        if (current.projectId.isBlank() || current.party.isEmpty() || current.isSaving) return
        val elapsed = current.basePlaySeconds + ((System.currentTimeMillis() - current.startTimeMs) / 1000L).toInt().coerceAtLeast(0)
        val slot = SaveSlot(
            id = current.saveId,
            projectId = current.projectId,
            slotName = slotName,
            currentMapId = current.currentMapId,
            playerX = current.playerX,
            playerY = current.playerY,
            facing = current.facing.key,
            party = current.party,
            defeatedTrainerIds = current.defeatedTrainerIds.toList(),
            potions = current.potions,
            spheres = current.spheres,
            badges = current.badges,
            playSeconds = elapsed
        )
        viewModelScope.launch {
            _state.update { it.copy(isSaving = true) }
            val result = repository.saveGameSlot(current.projectId, slot)
            result.onSuccess { savedId ->
                _state.update { it.copy(saveId = savedId, isSaving = false, toast = "Partida guardada en la nube ✓") }
            }.onFailure {
                _state.update { it.copy(isSaving = false, toast = "Error al guardar partida") }
            }
        }
    }
}

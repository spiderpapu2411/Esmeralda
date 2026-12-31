package com.example.data

import android.content.Context
import com.example.R
import com.example.model.Creature
import com.example.model.GameMap
import com.example.model.GameProject
import com.example.model.SampleRegionFactory
import com.example.model.SaveSlot
import com.example.model.SpriteAsset
import com.example.model.Trainer
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class GameRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Debes iniciar sesión con Google primero.")

    private fun projectsRef(uid: String) =
        db.collection("users").document(uid).collection("projects")

    private fun projectRef(uid: String, projectId: String) =
        projectsRef(uid).document(projectId)

    private fun sanitizeId(prefix: String): String =
        "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(12)}"

    // -------------------- OBSERVE STREAMS --------------------

    fun observeProjects(): Flow<List<GameProject>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/projects"
        emitAll(
            projectsRef(uid).snapshots()
                .map { snap ->
                    snap.toObjects(GameProject::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error -> handleStreamError(uid, error, path) }
        )
    }

    fun observeMaps(projectId: String): Flow<List<GameMap>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/projects/$projectId/maps"
        emitAll(
            projectRef(uid, projectId).collection("maps").snapshots()
                .map { snap ->
                    snap.toObjects(GameMap::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.name.lowercase() }
                }
                .catch { error -> handleStreamError(uid, error, path) }
        )
    }

    fun observeCreatures(projectId: String): Flow<List<Creature>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/projects/$projectId/creatures"
        emitAll(
            projectRef(uid, projectId).collection("creatures").snapshots()
                .map { snap ->
                    snap.toObjects(Creature::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.name.lowercase() }
                }
                .catch { error -> handleStreamError(uid, error, path) }
        )
    }

    fun observeTrainers(projectId: String): Flow<List<Trainer>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/projects/$projectId/trainers"
        emitAll(
            projectRef(uid, projectId).collection("trainers").snapshots()
                .map { snap ->
                    snap.toObjects(Trainer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.name.lowercase() }
                }
                .catch { error -> handleStreamError(uid, error, path) }
        )
    }

    fun observeSaves(projectId: String): Flow<List<SaveSlot>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/projects/$projectId/saves"
        emitAll(
            projectRef(uid, projectId).collection("saves").snapshots()
                .map { snap ->
                    snap.toObjects(SaveSlot::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error -> handleStreamError(uid, error, path) }
        )
    }

    fun observeAssets(projectId: String): Flow<List<SpriteAsset>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/projects/$projectId/assets"
        emitAll(
            projectRef(uid, projectId).collection("assets").snapshots()
                .map { snap ->
                    snap.toObjects(SpriteAsset::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.id }
                }
                .catch { error -> handleStreamError(uid, error, path) }
        )
    }

    private fun handleStreamError(uid: String, error: Throwable, path: String): Nothing {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
        }
        throw error
    }

    // -------------------- PROJECTS --------------------

    suspend fun createProject(
        title: String,
        description: String,
        includeStarterTemplate: Boolean
    ): Result<String> {
        val cleanTitle = title.trim().take(60)
        val cleanDesc = description.trim().take(240)
        if (cleanTitle.isEmpty()) return Result.failure(IllegalArgumentException("Escribe un nombre para el juego."))
        val projectId = sanitizeId("proj")
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/projects/$projectId"
        return try {
            val uid = requireUserId()
            val ref = projectRef(uid, projectId)
            path = ref.path
            val batch = db.batch()
            val startMapId = if (includeStarterTemplate) SampleRegionFactory.TOWN_MAP_ID else "map_inicio"
            val startX = if (includeStarterTemplate) 7 else 5
            val startY = if (includeStarterTemplate) 6 else 5

            batch.set(
                ref,
                mapOf(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "description" to cleanDesc,
                    "startMapId" to startMapId,
                    "startX" to startX,
                    "startY" to startY,
                    "schemaVersion" to 1,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            if (includeStarterTemplate) {
                SampleRegionFactory.starterCreatures(uid, projectId).forEach { (id, creature) ->
                    batch.set(ref.collection("creatures").document(id), creatureCreateMap(uid, projectId, creature))
                }
                SampleRegionFactory.starterMaps(uid, projectId).forEach { (id, map) ->
                    batch.set(ref.collection("maps").document(id), mapCreateMap(uid, projectId, map))
                }
                SampleRegionFactory.starterTrainers(uid, projectId).forEach { (id, trainer) ->
                    batch.set(ref.collection("trainers").document(id), trainerCreateMap(uid, projectId, trainer))
                }
            } else {
                val blankTiles = IntArray(16 * 12) { 0 }
                val blankMap = GameMap(
                    id = startMapId,
                    userId = uid,
                    projectId = projectId,
                    name = "Mapa Inicial",
                    width = 16,
                    height = 12,
                    tilesCsv = GameMap.encodeTiles(blankTiles)
                )
                batch.set(ref.collection("maps").document(startMapId), mapCreateMap(uid, projectId, blankMap))
            }

            batch.commit().await()
            Result.success(projectId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProject(projectId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/projects/$projectId"
        return try {
            val uid = requireUserId()
            val ref = projectRef(uid, projectId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // -------------------- MAPS --------------------

    private fun mapCreateMap(uid: String, projectId: String, map: GameMap): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "userId" to uid,
            "projectId" to projectId,
            "name" to map.name.trim().ifBlank { "Mapa" }.take(50),
            "width" to map.width.coerceIn(GameMap.MIN_SIZE, GameMap.MAX_SIZE),
            "height" to map.height.coerceIn(GameMap.MIN_SIZE, GameMap.MAX_SIZE),
            "theme" to map.theme,
            "customThemeName" to map.customThemeName?.trim()?.take(40),
            "customGroundHex" to map.customGroundHex?.takeIf { it.matches(Regex("^#[0-9A-Fa-f]{6}$")) },
            "groupName" to map.groupName?.trim()?.takeIf { it.isNotEmpty() }?.take(40),
            "encounterRatePercent" to map.encounterRatePercent.coerceIn(0, 100),
            "tilesCsv" to map.tilesCsv.ifBlank { "0" }.take(20000),
            "portals" to map.portals.take(30).map { it.toMap() },
            "signposts" to map.signposts.take(40).map { it.toMap() },
            "encounters" to map.encounters.take(20).map { it.toMap() },
            "battleLayout" to map.battleLayout,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }

    suspend fun saveMap(projectId: String, map: GameMap): Result<String> {
        val isNew = map.id.isBlank()
        val mapId = if (isNew) sanitizeId("map") else map.id
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/projects/$projectId/maps/$mapId"
        return try {
            val uid = requireUserId()
            val ref = projectRef(uid, projectId).collection("maps").document(mapId)
            path = ref.path
            if (isNew) {
                ref.set(mapCreateMap(uid, projectId, map)).await()
            } else {
                val updates = mutableMapOf<String, Any?>(
                    "name" to map.name.trim().ifBlank { "Mapa" }.take(50),
                    "width" to map.width.coerceIn(GameMap.MIN_SIZE, GameMap.MAX_SIZE),
                    "height" to map.height.coerceIn(GameMap.MIN_SIZE, GameMap.MAX_SIZE),
                    "theme" to map.theme,
                    "customThemeName" to map.customThemeName?.trim()?.take(40),
                    "customGroundHex" to map.customGroundHex?.takeIf { it.matches(Regex("^#[0-9A-Fa-f]{6}$")) },
                    "groupName" to map.groupName?.trim()?.takeIf { it.isNotEmpty() }?.take(40),
                    "encounterRatePercent" to map.encounterRatePercent.coerceIn(0, 100),
                    "tilesCsv" to map.tilesCsv.ifBlank { "0" }.take(20000),
                    "portals" to map.portals.take(30).map { it.toMap() },
                    "signposts" to map.signposts.take(40).map { it.toMap() },
                    "encounters" to map.encounters.take(20).map { it.toMap() },
                    "battleLayout" to map.battleLayout,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.update(updates).await()
            }
            Result.success(mapId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveProjectThemeBattleLayouts(
        projectId: String,
        layouts: Map<String, Map<String, Any>>
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/projects/$projectId"
        return try {
            val uid = requireUserId()
            val ref = projectRef(uid, projectId)
            path = ref.path
            ref.update(
                mapOf(
                    "themeBattleLayouts" to layouts,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMap(projectId: String, mapId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/projects/$projectId/maps/$mapId"
        return try {
            val uid = requireUserId()
            val ref = projectRef(uid, projectId).collection("maps").document(mapId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // -------------------- CREATURES --------------------

    private fun creatureCreateMap(uid: String, projectId: String, creature: Creature): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "userId" to uid,
            "projectId" to projectId,
            "name" to creature.name.trim().ifBlank { "Criatura" }.take(40),
            "elementType" to creature.elementType,
            "hp" to creature.hp.coerceIn(10, 300),
            "attack" to creature.attack.coerceIn(5, 200),
            "defense" to creature.defense.coerceIn(5, 200),
            "speed" to creature.speed.coerceIn(5, 200),
            "moves" to creature.moves.ifEmpty { listOf(com.example.model.MoveData()) }.take(4).map { it.toMap() },
            "frontSpriteBase64" to creature.frontSpriteBase64?.take(220_000),
            "backSpriteBase64" to creature.backSpriteBase64?.take(220_000),
            "followSpriteBase64" to creature.followSpriteBase64?.take(220_000),
            "followWalkSpriteBase64" to creature.followWalkSpriteBase64?.take(220_000),
            "silhouetteId" to creature.silhouetteId.coerceIn(0, 7),
            "accentColorHex" to creature.accentColorHex.ifBlank { "#10B981" },
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }

    suspend fun saveCreature(projectId: String, creature: Creature): Result<String> {
        val isNew = creature.id.isBlank()
        val creatureId = if (isNew) sanitizeId("cr") else creature.id
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/projects/$projectId/creatures/$creatureId"
        return try {
            val uid = requireUserId()
            val ref = projectRef(uid, projectId).collection("creatures").document(creatureId)
            path = ref.path
            if (isNew) {
                ref.set(creatureCreateMap(uid, projectId, creature)).await()
            } else {
                val updates = mutableMapOf<String, Any?>(
                    "name" to creature.name.trim().ifBlank { "Criatura" }.take(40),
                    "elementType" to creature.elementType,
                    "hp" to creature.hp.coerceIn(10, 300),
                    "attack" to creature.attack.coerceIn(5, 200),
                    "defense" to creature.defense.coerceIn(5, 200),
                    "speed" to creature.speed.coerceIn(5, 200),
                    "moves" to creature.moves.ifEmpty { listOf(com.example.model.MoveData()) }.take(4).map { it.toMap() },
                    "frontSpriteBase64" to creature.frontSpriteBase64?.take(220_000),
                    "backSpriteBase64" to creature.backSpriteBase64?.take(220_000),
                    "followSpriteBase64" to creature.followSpriteBase64?.take(220_000),
                    "followWalkSpriteBase64" to creature.followWalkSpriteBase64?.take(220_000),
                    "silhouetteId" to creature.silhouetteId.coerceIn(0, 7),
                    "accentColorHex" to creature.accentColorHex.ifBlank { "#10B981" },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.update(updates).await()
            }
            Result.success(creatureId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCreature(projectId: String, creatureId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/projects/$projectId/creatures/$creatureId"
        return try {
            val uid = requireUserId()
            val ref = projectRef(uid, projectId).collection("creatures").document(creatureId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // -------------------- TRAINERS / NPCS --------------------

    private fun trainerCreateMap(uid: String, projectId: String, trainer: Trainer): Map<String, Any> = mapOf(
        "userId" to uid,
        "projectId" to projectId,
        "name" to trainer.name.trim().ifBlank { "NPC" }.take(40),
        "role" to trainer.role,
        "mapId" to trainer.mapId,
        "posX" to trainer.posX.coerceIn(0, 64),
        "posY" to trainer.posY.coerceIn(0, 64),
        "facing" to trainer.facing,
        "spriteStyle" to trainer.spriteStyle.coerceIn(0, 5),
        "dialogIntro" to trainer.dialogIntro.take(300),
        "dialogAfter" to trainer.dialogAfter.take(300),
        "party" to trainer.party.take(6).map { it.toMap() },
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    suspend fun saveTrainer(projectId: String, trainer: Trainer): Result<String> {
        val isNew = trainer.id.isBlank()
        val trainerId = if (isNew) sanitizeId("tr") else trainer.id
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/projects/$projectId/trainers/$trainerId"
        return try {
            val uid = requireUserId()
            val ref = projectRef(uid, projectId).collection("trainers").document(trainerId)
            path = ref.path
            if (isNew) {
                ref.set(trainerCreateMap(uid, projectId, trainer)).await()
            } else {
                ref.update(
                    mapOf(
                        "name" to trainer.name.trim().ifBlank { "NPC" }.take(40),
                        "role" to trainer.role,
                        "mapId" to trainer.mapId,
                        "posX" to trainer.posX.coerceIn(0, 64),
                        "posY" to trainer.posY.coerceIn(0, 64),
                        "facing" to trainer.facing,
                        "spriteStyle" to trainer.spriteStyle.coerceIn(0, 5),
                        "dialogIntro" to trainer.dialogIntro.take(300),
                        "dialogAfter" to trainer.dialogAfter.take(300),
                        "party" to trainer.party.take(6).map { it.toMap() },
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(trainerId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTrainer(projectId: String, trainerId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/projects/$projectId/trainers/$trainerId"
        return try {
            val uid = requireUserId()
            val ref = projectRef(uid, projectId).collection("trainers").document(trainerId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // -------------------- SAVE SLOTS --------------------

    suspend fun saveGameSlot(projectId: String, slot: SaveSlot): Result<String> {
        val isNew = slot.id.isBlank()
        val saveId = if (isNew) sanitizeId("save") else slot.id
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/projects/$projectId/saves/$saveId"
        return try {
            val uid = requireUserId()
            val ref = projectRef(uid, projectId).collection("saves").document(saveId)
            path = ref.path
            val fields = mapOf(
                "slotName" to slot.slotName.trim().ifBlank { "Partida" }.take(50),
                "currentMapId" to slot.currentMapId,
                "playerX" to slot.playerX.coerceIn(0, 64),
                "playerY" to slot.playerY.coerceIn(0, 64),
                "facing" to slot.facing,
                "party" to slot.party.take(6).map { it.toMap() },
                "defeatedTrainerIds" to slot.defeatedTrainerIds.take(100),
                "potions" to slot.potions.coerceIn(0, 99),
                "spheres" to slot.spheres.coerceIn(0, 99),
                "badges" to slot.badges.coerceIn(0, 16),
                "playSeconds" to slot.playSeconds.coerceIn(0, 10_000_000),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (isNew) {
                ref.set(
                    fields + mapOf(
                        "userId" to uid,
                        "projectId" to projectId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(fields).await()
            }
            Result.success(saveId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSaveSlot(projectId: String, saveId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/projects/$projectId/saves/$saveId"
        return try {
            val uid = requireUserId()
            val ref = projectRef(uid, projectId).collection("saves").document(saveId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // -------------------- CUSTOM SPRITE ASSETS --------------------

    suspend fun saveAsset(
        projectId: String,
        assetId: String,
        category: String,
        label: String,
        spriteBase64: String,
        walkable: Boolean? = null
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/projects/$projectId/assets/$assetId"
        return try {
            val uid = requireUserId()
            val ref = projectRef(uid, projectId).collection("assets").document(assetId)
            path = ref.path
            val snapshot = ref.get().await()
            val cleanLabel = label.trim().ifBlank { assetId }.take(40)
            val cleanSprite = spriteBase64.take(720_000)
            if (!snapshot.exists()) {
                val createData = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "projectId" to projectId,
                    "category" to category,
                    "label" to cleanLabel,
                    "spriteBase64" to cleanSprite,
                    "walkable" to walkable,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                @Suppress("UNCHECKED_CAST")
                ref.set(createData.filterValues { it != null } as Map<String, Any>).await()
            } else {
                val updateData = mutableMapOf<String, Any?>(
                    "category" to category,
                    "label" to cleanLabel,
                    "spriteBase64" to cleanSprite,
                    "walkable" to walkable,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.update(updateData).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAsset(projectId: String, assetId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/projects/$projectId/assets/$assetId"
        return try {
            val uid = requireUserId()
            val ref = projectRef(uid, projectId).collection("assets").document(assetId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}

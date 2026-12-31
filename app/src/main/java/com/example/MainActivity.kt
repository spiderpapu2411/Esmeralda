package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.GameRepository
import com.example.data.signOutGoogle
import com.example.model.Creature
import com.example.model.GameMap
import com.example.model.GameProject
import com.example.model.MapTheme
import com.example.model.UiState
import com.example.ui.AuthScreen
import com.example.ui.BattleStageEditorScreen
import com.example.ui.CreatureEditorScreen
import com.example.ui.GamePlayerScreen
import com.example.ui.MapEditorScreen
import com.example.ui.PixelArtEditorScreen
import com.example.ui.ProjectHubScreen
import com.example.ui.ProjectsScreen
import com.example.ui.theme.EsmeraldaStudioTheme
import com.example.viewmodel.GameEngineViewModel
import com.example.viewmodel.StudioViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

private sealed interface AppScreen {
    data object Projects : AppScreen
    data class Hub(val project: GameProject) : AppScreen
    data class MapEdit(val project: GameProject, val map: GameMap) : AppScreen
    data class BattleStageEdit(val project: GameProject, val map: GameMap, val returnTo: AppScreen) : AppScreen
    data class CreatureEdit(
        val project: GameProject,
        val creature: Creature,
        val pendingShinyFront: String? = null,
        val pendingShinyBack: String? = null
    ) : AppScreen
    data class PixelEdit(
        val title: String,
        val initialBase64: String?,
        val maxBase64Length: Int,
        val returnTo: AppScreen,
        val onSave: (String) -> Unit
    ) : AppScreen
    data class Player(val project: GameProject) : AppScreen
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            EsmeraldaStudioTheme(darkTheme = true) {
                AppRoot()
            }
        }
    }
}

@Composable
private fun AppRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            AuthenticatedStudio(
                uid = user.uid,
                email = user.email.orEmpty()
            )
        }
    }
}

@Composable
private fun AuthenticatedStudio(uid: String, email: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val repository = remember(context) { GameRepository(context.applicationContext) }

    val studioVm: StudioViewModel = viewModel(
        key = "studio_$uid",
        factory = viewModelFactory {
            initializer { StudioViewModel(repository) }
        }
    )
    val engineVm: GameEngineViewModel = viewModel(
        key = "engine_$uid",
        factory = viewModelFactory {
            initializer { GameEngineViewModel(repository) }
        }
    )

    val projectsState by studioVm.projectsState.collectAsStateWithLifecycle()
    val mapsState by studioVm.mapsState.collectAsStateWithLifecycle()
    val creaturesState by studioVm.creaturesState.collectAsStateWithLifecycle()
    val trainersState by studioVm.trainersState.collectAsStateWithLifecycle()
    val savesState by studioVm.savesState.collectAsStateWithLifecycle()
    val assetsState by studioVm.assetsState.collectAsStateWithLifecycle()
    val isBusy by studioVm.isBusy.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        studioVm.messages.collect { msg -> snackbarHostState.showSnackbar(msg) }
    }

    var screen by remember { mutableStateOf<AppScreen>(AppScreen.Projects) }

    val allMaps = (mapsState as? UiState.Success)?.data.orEmpty()
    val allCreatures = (creaturesState as? UiState.Success)?.data.orEmpty()
    val allTrainers = (trainersState as? UiState.Success)?.data.orEmpty()
    val customAssetList = (assetsState as? UiState.Success)?.data.orEmpty()
    val customAssetMap = remember(customAssetList) {
        customAssetList.associate { it.id to it.spriteBase64 }
    }
    val customTileWalkable = remember(customAssetList) {
        buildMap {
            for (idx in 0 until com.example.model.TileType.CUSTOM_TILE_COUNT) {
                val asset = customAssetList.firstOrNull { it.id == com.example.model.SpriteAssetSlots.customTileAssetId(idx) }
                if (asset != null) {
                    put(com.example.model.TileType.customTileIdForIndex(idx), asset.walkable ?: false)
                }
            }
        }
    }
    val customTileLabels = remember(customAssetList) {
        buildMap {
            for (idx in 0 until com.example.model.TileType.CUSTOM_TILE_COUNT) {
                val asset = customAssetList.firstOrNull { it.id == com.example.model.SpriteAssetSlots.customTileAssetId(idx) }
                put(
                    com.example.model.TileType.customTileIdForIndex(idx),
                    asset?.label?.ifBlank { "Objeto ${idx + 1}" } ?: "Objeto ${idx + 1}"
                )
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when (val current = screen) {
            is AppScreen.Projects -> ProjectsScreen(
                projectsState = projectsState,
                userEmail = email,
                isBusy = isBusy,
                onOpenProject = { project ->
                    studioVm.selectProject(project.id)
                    screen = AppScreen.Hub(project)
                },
                onCreateProject = { title, desc, starter ->
                    studioVm.createProject(title, desc, starter)
                },
                onDeleteProject = { studioVm.deleteProject(it) },
                onSignOut = {
                    signOutGoogle(credentialManager, scope)
                }
            )

            is AppScreen.Hub -> ProjectHubScreen(
                project = current.project,
                mapsState = mapsState,
                creaturesState = creaturesState,
                trainersState = trainersState,
                savesState = savesState,
                assetsState = assetsState,
                onBack = {
                    studioVm.selectProject(null)
                    screen = AppScreen.Projects
                },
                onPlay = { loadSave ->
                    engineVm.startSession(
                        project = current.project,
                        maps = allMaps,
                        creatures = allCreatures,
                        trainers = allTrainers,
                        customAssets = customAssetMap,
                        customTileWalkable = customTileWalkable,
                        loadSave = loadSave
                    )
                    screen = AppScreen.Player(current.project)
                },
                onEditMap = { map -> screen = AppScreen.MapEdit(current.project, map) },
                onOpenBattleStage = { map ->
                    screen = AppScreen.BattleStageEdit(current.project, map, AppScreen.Hub(current.project))
                },
                onCreateMap = { name, theme: MapTheme, customThemeName, customGroundHex, width, height ->
                    val blank = IntArray(width * height) { 0 }
                    val newMap = GameMap(
                        projectId = current.project.id,
                        name = name,
                        width = width,
                        height = height,
                        theme = theme.key,
                        customThemeName = customThemeName,
                        customGroundHex = customGroundHex,
                        tilesCsv = GameMap.encodeTiles(blank)
                    )
                    studioVm.saveMap(newMap)
                },
                onDeleteMap = { studioVm.deleteMap(it) },
                onEditCreature = { creature -> screen = AppScreen.CreatureEdit(current.project, creature) },
                onCreateCreature = {
                    screen = AppScreen.CreatureEdit(
                        current.project,
                        Creature(projectId = current.project.id, name = "Nueva Criatura")
                    )
                },
                onDeleteCreature = { studioVm.deleteCreature(it) },
                onSaveTrainer = { studioVm.saveTrainer(it) },
                onDeleteTrainer = { studioVm.deleteTrainer(it) },
                onDeleteSave = { studioVm.deleteSaveSlot(it) },
                onOpenAssetPixelEditor = { slot, currentBase64 ->
                    val isCustomTile = slot.category == com.example.model.SpriteAssetSlots.CATEGORY_CUSTOM_TILE
                    screen = AppScreen.PixelEdit(
                        title = slot.label,
                        initialBase64 = currentBase64,
                        maxBase64Length = com.example.model.SpriteCodec.MAX_ASSET_BASE64_LENGTH,
                        returnTo = AppScreen.Hub(current.project),
                        onSave = { encoded ->
                            studioVm.saveAsset(
                                assetId = slot.id,
                                category = slot.category,
                                label = slot.label,
                                spriteBase64 = encoded,
                                walkable = if (isCustomTile) slot.defaultWalkable else null
                            )
                            screen = AppScreen.Hub(current.project)
                        }
                    )
                },
                onSaveAsset = { slot, encoded, customLabel, walkable ->
                    studioVm.saveAsset(slot.id, slot.category, customLabel, encoded, walkable)
                },
                onResetAsset = { slot ->
                    studioVm.resetAsset(slot.id, slot.label)
                },
                onNotify = { studioVm.notify(it) }
            )

            is AppScreen.MapEdit -> MapEditorScreen(
                initialMap = current.map,
                allMaps = allMaps,
                creatures = allCreatures,
                trainersOnMap = allTrainers.filter { it.mapId == current.map.id },
                customAssets = customAssetMap,
                customTileLabels = customTileLabels,
                onBack = { screen = AppScreen.Hub(current.project) },
                onOpenBattleStage = { draftMap ->
                    screen = AppScreen.BattleStageEdit(
                        project = current.project,
                        map = draftMap,
                        returnTo = AppScreen.MapEdit(current.project, draftMap)
                    )
                },
                onSave = { updated ->
                    studioVm.saveMap(updated) {
                        screen = AppScreen.Hub(current.project)
                    }
                }
            )

            is AppScreen.BattleStageEdit -> {
                val liveProject = (projectsState as? UiState.Success)?.data
                    ?.firstOrNull { it.id == current.project.id } ?: current.project
                BattleStageEditorScreen(
                    project = liveProject,
                    map = current.map,
                    creatures = allCreatures,
                    customAssets = customAssetMap,
                    onBack = { screen = current.returnTo },
                    onSaveMapLayout = { layout ->
                        val updatedMap = current.map.copy(battleLayout = layout.toMap())
                        studioVm.saveMap(updatedMap) {
                            screen = if (current.returnTo is AppScreen.MapEdit) {
                                AppScreen.MapEdit(liveProject, updatedMap)
                            } else {
                                AppScreen.Hub(liveProject)
                            }
                        }
                    },
                    onSaveThemeLayout = { themeKey, layout ->
                        val nextLayouts = (liveProject.themeBattleLayouts ?: emptyMap()).toMutableMap()
                        nextLayouts[themeKey] = layout.toMap()
                        val updatedProject = liveProject.copy(themeBattleLayouts = nextLayouts)
                        studioVm.saveProjectThemeBattleLayouts(nextLayouts) {
                            screen = if (current.returnTo is AppScreen.MapEdit) {
                                AppScreen.MapEdit(updatedProject, current.map)
                            } else {
                                AppScreen.Hub(updatedProject)
                            }
                        }
                    },
                    onSaveBgAsset = { assetId, label, b64 ->
                        studioVm.saveAsset(
                            assetId = assetId,
                            category = com.example.model.SpriteAssetSlots.CATEGORY_BATTLE_BG,
                            label = label,
                            spriteBase64 = b64
                        )
                    },
                    onResetBgAsset = { assetId, label ->
                        studioVm.resetAsset(assetId, label)
                    },
                    onNotify = { studioVm.notify(it) }
                )
            }

            is AppScreen.CreatureEdit -> {
                val existingShinyFront = current.pendingShinyFront
                    ?: current.creature.id.takeIf { it.isNotBlank() }?.let {
                        customAssetMap[com.example.model.SpriteAssetSlots.shinyFrontAssetId(it)]
                    }
                val existingShinyBack = current.pendingShinyBack
                    ?: current.creature.id.takeIf { it.isNotBlank() }?.let {
                        customAssetMap[com.example.model.SpriteAssetSlots.shinyBackAssetId(it)]
                    }
                CreatureEditorScreen(
                    initial = current.creature,
                    initialShinyFrontBase64 = existingShinyFront,
                    initialShinyBackBase64 = existingShinyBack,
                    onBack = { screen = AppScreen.Hub(current.project) },
                    onOpenPixelEditor = { draft, slotKey, currentBase64 ->
                        val isShinySlot = slotKey.startsWith("shiny_")
                        val slotTitle = when (slotKey) {
                            "back" -> "Sprite espalda"
                            "follow" -> "Seguir — Sprite 1"
                            "follow_walk" -> "Seguir — Sprite 2"
                            "shiny_front" -> "Shiny Frente"
                            "shiny_back" -> "Shiny Espalda"
                            else -> "Sprite frontal"
                        }
                        screen = AppScreen.PixelEdit(
                            title = slotTitle,
                            initialBase64 = currentBase64,
                            maxBase64Length = if (isShinySlot) {
                                com.example.model.SpriteCodec.MAX_ASSET_BASE64_LENGTH
                            } else {
                                com.example.model.SpriteCodec.MAX_CREATURE_BASE64_LENGTH
                            },
                            returnTo = AppScreen.CreatureEdit(current.project, draft, existingShinyFront, existingShinyBack),
                            onSave = { encoded ->
                                when (slotKey) {
                                    "shiny_front" -> screen = AppScreen.CreatureEdit(current.project, draft, encoded, existingShinyBack)
                                    "shiny_back" -> screen = AppScreen.CreatureEdit(current.project, draft, existingShinyFront, encoded)
                                    else -> {
                                        val updated = when (slotKey) {
                                            "back" -> draft.copy(backSpriteBase64 = encoded)
                                            "follow" -> draft.copy(followSpriteBase64 = encoded)
                                            "follow_walk" -> draft.copy(followWalkSpriteBase64 = encoded)
                                            else -> draft.copy(frontSpriteBase64 = encoded)
                                        }
                                        screen = AppScreen.CreatureEdit(current.project, updated, existingShinyFront, existingShinyBack)
                                    }
                                }
                            }
                        )
                    },
                    onSave = { updated, shinyFrontB64, shinyBackB64 ->
                        studioVm.saveCreature(updated) { savedId ->
                            val frontAssetId = com.example.model.SpriteAssetSlots.shinyFrontAssetId(savedId)
                            val backAssetId = com.example.model.SpriteAssetSlots.shinyBackAssetId(savedId)
                            if (!shinyFrontB64.isNullOrBlank()) {
                                studioVm.saveAsset(frontAssetId, com.example.model.SpriteAssetSlots.CATEGORY_SHINY, "Shiny Frente ${updated.name}", shinyFrontB64)
                            } else if (customAssetMap.containsKey(frontAssetId)) {
                                studioVm.resetAsset(frontAssetId, "Shiny Frente ${updated.name}")
                            }
                            if (!shinyBackB64.isNullOrBlank()) {
                                studioVm.saveAsset(backAssetId, com.example.model.SpriteAssetSlots.CATEGORY_SHINY, "Shiny Espalda ${updated.name}", shinyBackB64)
                            } else if (customAssetMap.containsKey(backAssetId)) {
                                studioVm.resetAsset(backAssetId, "Shiny Espalda ${updated.name}")
                            }
                            screen = AppScreen.Hub(current.project)
                        }
                    },
                    onNotify = { studioVm.notify(it) }
                )
            }

            is AppScreen.PixelEdit -> PixelArtEditorScreen(
                title = current.title,
                initialBase64 = current.initialBase64,
                maxBase64Length = current.maxBase64Length,
                onBack = { screen = current.returnTo },
                onSaveBase64 = { encoded -> current.onSave(encoded) }
            )

            is AppScreen.Player -> GamePlayerScreen(
                engineVm = engineVm,
                onExit = { screen = AppScreen.Hub(current.project) }
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

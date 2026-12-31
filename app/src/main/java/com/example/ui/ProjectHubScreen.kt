package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SportsMma
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.parseHexColor
import com.example.engine.CreatureSpriteView
import com.example.model.Creature
import com.example.model.ElementType
import com.example.model.GameMap
import com.example.model.GameProject
import com.example.model.MapTheme
import com.example.model.SaveSlot
import com.example.model.SpriteAsset
import com.example.model.SpriteSlotSpec
import com.example.model.Trainer
import com.example.model.TrainerRole
import com.example.model.UiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectHubScreen(
    project: GameProject,
    mapsState: UiState<List<GameMap>>,
    creaturesState: UiState<List<Creature>>,
    trainersState: UiState<List<Trainer>>,
    savesState: UiState<List<SaveSlot>>,
    assetsState: UiState<List<SpriteAsset>>,
    onBack: () -> Unit,
    onPlay: (SaveSlot?) -> Unit,
    onEditMap: (GameMap) -> Unit,
    onOpenBattleStage: (GameMap) -> Unit = {},
    onCreateMap: (
        name: String,
        theme: MapTheme,
        customThemeName: String?,
        customGroundHex: String?,
        width: Int,
        height: Int
    ) -> Unit,
    onDeleteMap: (String) -> Unit,
    onEditCreature: (Creature) -> Unit,
    onCreateCreature: () -> Unit,
    onDeleteCreature: (String) -> Unit,
    onSaveTrainer: (Trainer) -> Unit,
    onDeleteTrainer: (String) -> Unit,
    onDeleteSave: (String) -> Unit,
    onOpenAssetPixelEditor: (SpriteSlotSpec, String?) -> Unit,
    onSaveAsset: (SpriteSlotSpec, String, String, Boolean?) -> Unit,
    onResetAsset: (SpriteSlotSpec) -> Unit,
    onNotify: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showNewMapDialog by remember { mutableStateOf(false) }
    var editingTrainer by remember { mutableStateOf<Trainer?>(null) }

    val maps = (mapsState as? UiState.Success)?.data.orEmpty()
    val creatures = (creaturesState as? UiState.Success)?.data.orEmpty()
    val trainers = (trainersState as? UiState.Success)?.data.orEmpty()
    val saves = (savesState as? UiState.Success)?.data.orEmpty()

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("hub_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Volver a proyectos")
                    }
                },
                title = {
                    Text(
                        text = project.title,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                actions = {
                    Button(
                        onClick = { onPlay(null) },
                        enabled = maps.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .testTag("play_game_button")
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Jugar")
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Rounded.GridView, contentDescription = null) },
                    label = { Text("Mapas") },
                    modifier = Modifier.testTag("tab_maps")
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Rounded.Pets, contentDescription = null) },
                    label = { Text("Criaturas") },
                    modifier = Modifier.testTag("tab_creatures")
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Rounded.Group, contentDescription = null) },
                    label = { Text("Gente") },
                    modifier = Modifier.testTag("tab_trainers")
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = { Icon(Icons.Rounded.Palette, contentDescription = null) },
                    label = { Text("Sprites") },
                    modifier = Modifier.testTag("tab_sprites")
                )
                NavigationBarItem(
                    selected = selectedTab == 4,
                    onClick = { selectedTab = 4 },
                    icon = { Icon(Icons.Rounded.Save, contentDescription = null) },
                    label = { Text("Partidas") },
                    modifier = Modifier.testTag("tab_saves")
                )
            }
        },
        floatingActionButton = {
            if (selectedTab in 0..2) {
                FloatingActionButton(
                    onClick = {
                        when (selectedTab) {
                            0 -> showNewMapDialog = true
                            1 -> onCreateCreature()
                            2 -> editingTrainer = Trainer(
                                projectId = project.id,
                                mapId = maps.firstOrNull()?.id.orEmpty(),
                                name = "Nuevo NPC",
                                role = TrainerRole.NPC.key
                            )
                        }
                    },
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary,
                    modifier = Modifier.testTag("hub_add_fab")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Agregar elemento")
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (selectedTab) {
                0 -> MapsTab(mapsState, onEditMap, onOpenBattleStage, onDeleteMap)
                1 -> CreaturesTab(creaturesState, onEditCreature, onDeleteCreature)
                2 -> TrainersTab(
                    trainersState = trainersState,
                    maps = maps,
                    onEdit = { editingTrainer = it },
                    onDelete = onDeleteTrainer
                )
                3 -> GraphicsTab(
                    assetsState = assetsState,
                    onOpenPixelEditor = onOpenAssetPixelEditor,
                    onSaveAsset = onSaveAsset,
                    onResetAsset = onResetAsset,
                    onNotify = onNotify
                )
                4 -> SavesTab(
                    savesState = savesState,
                    maps = maps,
                    onContinue = { onPlay(it) },
                    onDelete = onDeleteSave
                )
            }
        }
    }

    if (showNewMapDialog) {
        NewMapDialog(
            onDismiss = { showNewMapDialog = false },
            onCreate = { name, theme, customName, customHex, w, h ->
                showNewMapDialog = false
                onCreateMap(name, theme, customName, customHex, w, h)
            }
        )
    }

    editingTrainer?.let { trainer ->
        TrainerEditorDialog(
            initial = trainer,
            maps = maps,
            creatures = creatures,
            onDismiss = { editingTrainer = null },
            onSave = { updated ->
                onSaveTrainer(updated)
                editingTrainer = null
            }
        )
    }
}

@Composable
private fun MapsTab(
    state: UiState<List<GameMap>>,
    onEdit: (GameMap) -> Unit,
    onOpenBattleStage: (GameMap) -> Unit,
    onDelete: (String) -> Unit
) {
    when (state) {
        is UiState.Loading -> CenteredProgress()
        is UiState.Error -> ErrorBanner(state.message)
        is UiState.Success -> {
            if (state.data.isEmpty()) {
                EmptyHint("Sin mapas aún", "Pulsa + para crear tu primer mapa pixel art.")
            } else {
                val grouped = remember(state.data) {
                    state.data.groupBy { it.groupName?.trim()?.takeIf(String::isNotEmpty) ?: "Sin grupo" }
                        .entries
                        .sortedBy { if (it.key == "Sin grupo") "zzz" else it.key.lowercase() }
                }
                val collapsedGroups = remember { androidx.compose.runtime.mutableStateMapOf<String, Boolean>() }

                LazyColumn(
                    contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    grouped.forEach { (grpName, groupMaps) ->
                        val isCollapsed = collapsedGroups[grpName] == true
                        item(key = "grp_hdr_$grpName") {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { collapsedGroups[grpName] = !isCollapsed }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Rounded.Folder, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                                    Text(
                                        text = "$grpName (${groupMaps.size})",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        imageVector = if (isCollapsed) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess,
                                        contentDescription = if (isCollapsed) "Expandir grupo" else "Contraer grupo"
                                    )
                                }
                            }
                        }
                        if (!isCollapsed) {
                            items(groupMaps, key = { it.id }) { map ->
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable { onEdit(map) }
                                        .testTag("map_card_${map.id}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(46.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(MaterialTheme.colorScheme.primaryContainer),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                Icons.Rounded.GridView,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(map.name, style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                "${map.width}×${map.height} · ${map.displayThemeLabel()} · ${map.portals.size} portales · ${map.signposts.size} carteles",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        IconButton(onClick = { onOpenBattleStage(map) }) {
                                            Icon(Icons.Rounded.SportsMma, contentDescription = "Arena de pelea", tint = MaterialTheme.colorScheme.primary)
                                        }
                                        IconButton(onClick = { onEdit(map) }) {
                                            Icon(Icons.Rounded.Edit, contentDescription = "Editar mapa")
                                        }
                                        if (state.data.size > 1) {
                                            IconButton(onClick = { onDelete(map.id) }) {
                                                Icon(
                                                    Icons.Rounded.DeleteOutline,
                                                    contentDescription = "Eliminar mapa",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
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
private fun CreaturesTab(
    state: UiState<List<Creature>>,
    onEdit: (Creature) -> Unit,
    onDelete: (String) -> Unit
) {
    when (state) {
        is UiState.Loading -> CenteredProgress()
        is UiState.Error -> ErrorBanner(state.message)
        is UiState.Success -> {
            if (state.data.isEmpty()) {
                EmptyHint("Sin criaturas", "Pulsa + para crear una ranura y subir su sprite o pintarlo.")
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(state.data, key = { it.id }) { creature ->
                        val type = ElementType.fromKey(creature.elementType)
                        val hasCustomArt = !creature.frontSpriteBase64.isNullOrBlank()
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onEdit(creature) }
                                .testTag("creature_card_${creature.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.size(64.dp)
                                ) {
                                    CreatureSpriteView(
                                        creature = creature,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(6.dp)
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(creature.name, style = MaterialTheme.typography.titleMedium)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = type.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = type.color
                                        )
                                        Text(
                                            text = if (hasCustomArt) "Sprite listo" else "Ranura editable",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (hasCustomArt) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                    Text(
                                        text = "PS ${creature.hp} · ATQ ${creature.attack} · DEF ${creature.defense} · VEL ${creature.speed}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { onDelete(creature.id) }) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = "Eliminar criatura",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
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
private fun TrainersTab(
    trainersState: UiState<List<Trainer>>,
    maps: List<GameMap>,
    onEdit: (Trainer) -> Unit,
    onDelete: (String) -> Unit
) {
    when (trainersState) {
        is UiState.Loading -> CenteredProgress()
        is UiState.Error -> ErrorBanner(trainersState.message)
        is UiState.Success -> {
            if (trainersState.data.isEmpty()) {
                EmptyHint("Sin NPCs ni entrenadores", "Pulsa + para colocar curadores, guías o rivales en tus mapas.")
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(trainersState.data, key = { it.id }) { trainer ->
                        val mapName = maps.firstOrNull { it.id == trainer.mapId }?.name ?: "Mapa"
                        val role = TrainerRole.fromKey(trainer.role)
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onEdit(trainer) }
                                .testTag("trainer_card_${trainer.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.secondaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Rounded.Group,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(trainer.name, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${role.label} · $mapName (${trainer.posX},${trainer.posY})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (role == TrainerRole.TRAINER) {
                                        Text(
                                            "Equipo: ${trainer.party.size} criatura(s)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                IconButton(onClick = { onDelete(trainer.id) }) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = "Eliminar personaje",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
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
private fun SavesTab(
    savesState: UiState<List<SaveSlot>>,
    maps: List<GameMap>,
    onContinue: (SaveSlot) -> Unit,
    onDelete: (String) -> Unit
) {
    when (savesState) {
        is UiState.Loading -> CenteredProgress()
        is UiState.Error -> ErrorBanner(savesState.message)
        is UiState.Success -> {
            if (savesState.data.isEmpty()) {
                EmptyHint("Sin partidas guardadas", "Entra a 'Jugar' y guarda desde el menú para respaldar tu avance.")
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 32.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(savesState.data, key = { it.id }) { save ->
                        val mapName = maps.firstOrNull { it.id == save.currentMapId }?.name ?: save.currentMapId
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(save.slotName, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "$mapName · Medallas: ${save.badges} · Equipo: ${save.party.size}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Button(
                                    onClick = { onContinue(save) },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text("Seguir")
                                }
                                IconButton(onClick = { onDelete(save.id) }) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = "Borrar guardado",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private val customBiomeSwatches = listOf(
    "#66C256", "#3E9C48", "#6B7785", "#DCEEFB", "#E2B96E",
    "#7A4236", "#F2DCA0", "#4F6B4E", "#8A8174", "#2C4246",
    "#6D28D9", "#BE185D", "#0E7490", "#A16207"
)

private val mapSizePresets = listOf(
    16 to 12,
    24 to 18,
    32 to 24,
    48 to 32,
    64 to 48
)

@Composable
private fun NewMapDialog(
    onDismiss: () -> Unit,
    onCreate: (
        name: String,
        theme: MapTheme,
        customThemeName: String?,
        customGroundHex: String?,
        width: Int,
        height: Int
    ) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var theme by remember { mutableStateOf(MapTheme.EMERALD) }
    var customThemeName by remember { mutableStateOf("") }
    var customGroundHex by remember { mutableStateOf("#6D28D9") }
    var widthText by remember { mutableStateOf("24") }
    var heightText by remember { mutableStateOf("18") }

    val parsedW = (widthText.toIntOrNull() ?: 16).coerceIn(GameMap.MIN_SIZE, GameMap.MAX_SIZE)
    val parsedH = (heightText.toIntOrNull() ?: 12).coerceIn(GameMap.MIN_SIZE, GameMap.MAX_SIZE)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nuevo mapa") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(50) },
                    label = { Text("Nombre del mapa") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Ambiente / Bioma", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MapTheme.entries.forEach { option ->
                        val previewColor = parseHexColor(option.previewHex)
                        FilterChip(
                            selected = theme == option,
                            onClick = { theme = option },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(previewColor)
                                        .border(1.dp, Color.Black.copy(alpha = 0.25f), CircleShape)
                                )
                            },
                            label = { Text(option.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                if (theme == MapTheme.CUSTOM) {
                    OutlinedTextField(
                        value = customThemeName,
                        onValueChange = { customThemeName = it.take(40) },
                        label = { Text("Nombre de tu bioma") },
                        placeholder = { Text("Ej: Reino Cristal") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Color base del suelo", style = MaterialTheme.typography.labelSmall)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        customBiomeSwatches.forEach { hex ->
                            val selected = customGroundHex.equals(hex, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable { customGroundHex = hex }
                                    .padding(6.dp)
                                    .clip(CircleShape)
                                    .background(parseHexColor(hex))
                                    .border(
                                        width = if (selected) 3.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.3f),
                                        shape = CircleShape
                                    )
                            )
                        }
                    }
                    OutlinedTextField(
                        value = customGroundHex,
                        onValueChange = { raw ->
                            val cleaned = raw.trim().take(7)
                            customGroundHex = if (cleaned.startsWith("#")) cleaned else "#$cleaned".take(7)
                        },
                        label = { Text("Color hex (#RRGGBB)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Text("Tamaño personalizado (${GameMap.MIN_SIZE}–${GameMap.MAX_SIZE})", style = MaterialTheme.typography.labelLarge)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = widthText,
                        onValueChange = { widthText = it.filter(Char::isDigit).take(2) },
                        label = { Text("Ancho") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = heightText,
                        onValueChange = { heightText = it.filter(Char::isDigit).take(2) },
                        label = { Text("Alto") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    mapSizePresets.forEach { (pw, ph) ->
                        FilterChip(
                            selected = parsedW == pw && parsedH == ph,
                            onClick = {
                                widthText = pw.toString()
                                heightText = ph.toString()
                            },
                            label = { Text("${pw}×${ph}", style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val validHex = if (Regex("^#[0-9A-Fa-f]{6}$").matches(customGroundHex)) customGroundHex.uppercase() else "#6D28D9"
                    onCreate(
                        name.ifBlank { "Ruta Nueva" },
                        theme,
                        if (theme == MapTheme.CUSTOM) customThemeName.trim().ifBlank { "Mi Bioma" } else null,
                        if (theme == MapTheme.CUSTOM) validHex else null,
                        parsedW,
                        parsedH
                    )
                }
            ) {
                Text("Crear (${parsedW}×${parsedH})")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
private fun CenteredProgress() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}

@Composable
private fun ErrorBanner(message: String) {
    Box(Modifier.fillMaxWidth().padding(16.dp)) {
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.14f))) {
            Text(message, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp))
        }
    }
}

@Composable
private fun EmptyHint(title: String, body: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Text(
                body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

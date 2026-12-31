package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.GameRepository
import com.example.model.Creature
import com.example.model.GameMap
import com.example.model.GameProject
import com.example.model.SaveSlot
import com.example.model.SpriteAsset
import com.example.model.Trainer
import com.example.model.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class StudioViewModel(private val repository: GameRepository) : ViewModel() {

    private val _selectedProjectId = MutableStateFlow<String?>(null)
    val selectedProjectId: StateFlow<String?> = _selectedProjectId.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    val projectsState: StateFlow<UiState<List<GameProject>>> = repository.observeProjects()
        .map<List<GameProject>, UiState<List<GameProject>>> { UiState.Success(it) }
        .catch { emit(unwrapError("No se pudieron cargar tus proyectos.", it)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val mapsState: StateFlow<UiState<List<GameMap>>> = _selectedProjectId
        .flatMapLatest { pid ->
            if (pid.isNullOrBlank()) flowOf<UiState<List<GameMap>>>(UiState.Success(emptyList()))
            else repository.observeMaps(pid)
                .map<List<GameMap>, UiState<List<GameMap>>> { UiState.Success(it) }
                .catch { emit(unwrapError("No se pudieron cargar los mapas.", it)) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val creaturesState: StateFlow<UiState<List<Creature>>> = _selectedProjectId
        .flatMapLatest { pid ->
            if (pid.isNullOrBlank()) flowOf<UiState<List<Creature>>>(UiState.Success(emptyList()))
            else repository.observeCreatures(pid)
                .map<List<Creature>, UiState<List<Creature>>> { UiState.Success(it) }
                .catch { emit(unwrapError("No se pudieron cargar las criaturas.", it)) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val trainersState: StateFlow<UiState<List<Trainer>>> = _selectedProjectId
        .flatMapLatest { pid ->
            if (pid.isNullOrBlank()) flowOf<UiState<List<Trainer>>>(UiState.Success(emptyList()))
            else repository.observeTrainers(pid)
                .map<List<Trainer>, UiState<List<Trainer>>> { UiState.Success(it) }
                .catch { emit(unwrapError("No se pudieron cargar los personajes.", it)) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val savesState: StateFlow<UiState<List<SaveSlot>>> = _selectedProjectId
        .flatMapLatest { pid ->
            if (pid.isNullOrBlank()) flowOf<UiState<List<SaveSlot>>>(UiState.Success(emptyList()))
            else repository.observeSaves(pid)
                .map<List<SaveSlot>, UiState<List<SaveSlot>>> { UiState.Success(it) }
                .catch { emit(unwrapError("No se pudieron cargar las partidas.", it)) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val assetsState: StateFlow<UiState<List<SpriteAsset>>> = _selectedProjectId
        .flatMapLatest { pid ->
            if (pid.isNullOrBlank()) flowOf<UiState<List<SpriteAsset>>>(UiState.Success(emptyList()))
            else repository.observeAssets(pid)
                .map<List<SpriteAsset>, UiState<List<SpriteAsset>>> { UiState.Success(it) }
                .catch { emit(unwrapError("No se pudieron cargar los gráficos.", it)) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private fun unwrapError(fallback: String, error: Throwable): UiState.Error {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val root = firestoreError ?: error
        return UiState.Error(root.localizedMessage ?: fallback)
    }

    fun selectProject(projectId: String?) {
        _selectedProjectId.value = projectId
    }

    fun notify(message: String) {
        _messages.tryEmit(message)
    }

    fun createProject(title: String, description: String, includeStarter: Boolean, onCreated: (String) -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.createProject(title, description, includeStarter)
            _isBusy.value = false
            result.onSuccess { id ->
                _messages.tryEmit("Proyecto creado en la nube.")
                onCreated(id)
            }.onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "No se pudo crear el proyecto.")
            }
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            val result = repository.deleteProject(projectId)
            result.onSuccess {
                if (_selectedProjectId.value == projectId) _selectedProjectId.value = null
                _messages.tryEmit("Proyecto eliminado.")
            }.onFailure {
                _messages.tryEmit("No se pudo eliminar el proyecto.")
            }
        }
    }

    fun saveMap(map: GameMap, onSaved: (String) -> Unit = {}) {
        val pid = _selectedProjectId.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveMap(pid, map)
            _isBusy.value = false
            result.onSuccess { id ->
                _messages.tryEmit("Mapa guardado.")
                onSaved(id)
            }.onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "Error al guardar el mapa.")
            }
        }
    }

    fun deleteMap(mapId: String) {
        val pid = _selectedProjectId.value ?: return
        viewModelScope.launch {
            repository.deleteMap(pid, mapId)
                .onSuccess { _messages.tryEmit("Mapa eliminado.") }
                .onFailure { _messages.tryEmit("Error al eliminar el mapa.") }
        }
    }

    fun saveCreature(creature: Creature, onSaved: (String) -> Unit = {}) {
        val pid = _selectedProjectId.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveCreature(pid, creature)
            _isBusy.value = false
            result.onSuccess { id ->
                _messages.tryEmit("Criatura guardada.")
                onSaved(id)
            }.onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "Error al guardar la criatura.")
            }
        }
    }

    fun deleteCreature(creatureId: String) {
        val pid = _selectedProjectId.value ?: return
        viewModelScope.launch {
            repository.deleteCreature(pid, creatureId)
                .onSuccess { _messages.tryEmit("Criatura eliminada.") }
                .onFailure { _messages.tryEmit("Error al eliminar la criatura.") }
        }
    }

    fun saveTrainer(trainer: Trainer, onSaved: (String) -> Unit = {}) {
        val pid = _selectedProjectId.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveTrainer(pid, trainer)
            _isBusy.value = false
            result.onSuccess { id ->
                _messages.tryEmit("Personaje guardado.")
                onSaved(id)
            }.onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "Error al guardar el personaje.")
            }
        }
    }

    fun deleteTrainer(trainerId: String) {
        val pid = _selectedProjectId.value ?: return
        viewModelScope.launch {
            repository.deleteTrainer(pid, trainerId)
                .onSuccess { _messages.tryEmit("Personaje eliminado.") }
                .onFailure { _messages.tryEmit("Error al eliminar el personaje.") }
        }
    }

    fun saveGameSlot(slot: SaveSlot, onDone: (Result<String>) -> Unit = {}) {
        val pid = _selectedProjectId.value ?: return
        viewModelScope.launch {
            val result = repository.saveGameSlot(pid, slot)
            result.onSuccess { _messages.tryEmit("Partida guardada en la nube.") }
                .onFailure { _messages.tryEmit("No se pudo guardar la partida.") }
            onDone(result)
        }
    }

    fun deleteSaveSlot(saveId: String) {
        val pid = _selectedProjectId.value ?: return
        viewModelScope.launch {
            repository.deleteSaveSlot(pid, saveId)
                .onSuccess { _messages.tryEmit("Partida eliminada.") }
                .onFailure { _messages.tryEmit("Error al eliminar la partida.") }
        }
    }

    fun saveAsset(
        assetId: String,
        category: String,
        label: String,
        spriteBase64: String,
        walkable: Boolean? = null
    ) {
        val pid = _selectedProjectId.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveAsset(pid, assetId, category, label, spriteBase64, walkable)
            _isBusy.value = false
            result.onSuccess { _messages.tryEmit("Sprite \"$label\" guardado.") }
                .onFailure { err -> _messages.tryEmit(err.localizedMessage ?: "No se pudo guardar el sprite.") }
        }
    }

    fun resetAsset(assetId: String, label: String) {
        val pid = _selectedProjectId.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.deleteAsset(pid, assetId)
            _isBusy.value = false
            result.onSuccess { _messages.tryEmit("\"$label\" restaurado al estilo retro.") }
                .onFailure { _messages.tryEmit("No se pudo restaurar el sprite.") }
        }
    }

    fun saveProjectThemeBattleLayouts(
        layouts: Map<String, Map<String, Any>>,
        onDone: () -> Unit = {}
    ) {
        val pid = _selectedProjectId.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveProjectThemeBattleLayouts(pid, layouts)
            _isBusy.value = false
            result.onSuccess {
                _messages.tryEmit("Arena del bioma guardada.")
                onDone()
            }.onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "No se pudo guardar la arena.")
            }
        }
    }
}

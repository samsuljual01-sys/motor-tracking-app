package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.model.MotorCircuit
import com.example.data.repository.MotorCircuitRepository
import com.example.data.sync.CircuitSyncManager
import com.example.data.sync.CircuitSyncParser
import com.example.data.sync.SyncStatusState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class PanelSummary(
    val panelNo: String,
    val totalCount: Int,
    val frontCount: Int,
    val backCount: Int,
    val circuits: List<MotorCircuit>
)

class MotorViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: MotorCircuitRepository
    private val syncManager: CircuitSyncManager
    private val uiPrefs = application.getSharedPreferences(UI_PREFS_NAME, android.content.Context.MODE_PRIVATE)

    val syncState: StateFlow<SyncStatusState>

    init {
        val database = AppDatabase.getDatabase(application, viewModelScope)
        repository = MotorCircuitRepository(database.motorCircuitDao())
        syncManager = CircuitSyncManager(application)
        syncState = syncManager.syncState

        // Auto-sync when device connects or reconnects to the internet
        syncManager.registerAutoSyncCallback {
            syncNow(force = false)
        }
        // Check for updates silently on app startup if internet is available
        syncNow(force = false)
    }

    override fun onCleared() {
        super.onCleared()
        syncManager.unregisterAutoSyncCallback()
    }

    val allCircuits = repository.allCircuits.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val favoriteCircuits = repository.favoriteCircuits.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedSideFilter = MutableStateFlow("All") // "All", "Front Side", "Back Side"
    val selectedSideFilter: StateFlow<String> = _selectedSideFilter.asStateFlow()

    private val _selectedStarterFilter = MutableStateFlow("All") // "All", "Star-Delta", "DOL", "VFD", "Soft Starter"
    val selectedStarterFilter: StateFlow<String> = _selectedStarterFilter.asStateFlow()

    private val _selectedPanelFilter = MutableStateFlow("All") // "All", "Panel-01", ...
    val selectedPanelFilter: StateFlow<String> = _selectedPanelFilter.asStateFlow()

    private val _selectedTab = MutableStateFlow(0) // 0: Search & List, 1: Panels Rack, 2: Favorites, 3: Specs/Stats
    val selectedTab: StateFlow<Int> = _selectedTab.asStateFlow()

    private val _selectedCircuitForDetail = MutableStateFlow<MotorCircuit?>(null)
    val selectedCircuitForDetail: StateFlow<MotorCircuit?> = _selectedCircuitForDetail.asStateFlow()

    private val _isAddEditOpen = MutableStateFlow(false)
    val isAddEditOpen: StateFlow<Boolean> = _isAddEditOpen.asStateFlow()

    private val _circuitToEdit = MutableStateFlow<MotorCircuit?>(null)
    val circuitToEdit: StateFlow<MotorCircuit?> = _circuitToEdit.asStateFlow()

    private val _isBengali = MutableStateFlow(uiPrefs.getBoolean(KEY_IS_BENGALI, false))
    val isBengali: StateFlow<Boolean> = _isBengali.asStateFlow()

    private val _isDarkTheme = MutableStateFlow(uiPrefs.getBoolean(KEY_IS_DARK_THEME, false))
    val isDarkTheme: StateFlow<Boolean> = _isDarkTheme.asStateFlow()

    private val _isSearchOpen = MutableStateFlow(false)
    val isSearchOpen: StateFlow<Boolean> = _isSearchOpen.asStateFlow()

    // Filtered circuits based on search, side, starter, and panel
    val filteredCircuits: StateFlow<List<MotorCircuit>> = combine(
        allCircuits,
        _searchQuery,
        _selectedSideFilter,
        _selectedStarterFilter,
        _selectedPanelFilter
    ) { circuits, query, side, starter, panel ->
        circuits.distinctBy { "${it.circuitId}_${it.panelNo}" }.filter { circuit ->
            val matchesQuery = if (query.isBlank()) {
                true
            } else {
                val q = query.trim().lowercase()
                circuit.circuitId.lowercase().contains(q) ||
                        circuit.panelNo.lowercase().contains(q) ||
                        circuit.motorDescription.lowercase().contains(q) ||
                        circuit.powerRating.lowercase().contains(q) ||
                        circuit.ratedCurrent.lowercase().contains(q) ||
                        circuit.voltage.lowercase().contains(q) ||
                        circuit.rpm.lowercase().contains(q) ||
                        circuit.starterType.lowercase().contains(q) ||
                        circuit.panelSide.lowercase().contains(q) ||
                        circuit.userNotes.lowercase().contains(q)
            }

            val matchesSide = when (side) {
                "Front Side" -> circuit.panelSide.equals("Front Side", ignoreCase = true)
                "Back Side" -> circuit.panelSide.equals("Back Side", ignoreCase = true)
                else -> true
            }

            val matchesStarter = if (starter == "All") {
                true
            } else {
                circuit.starterType.equals(starter, ignoreCase = true)
            }

            val matchesPanel = if (panel == "All") {
                true
            } else {
                circuit.panelNo.equals(panel, ignoreCase = true)
            }

            matchesQuery && matchesSide && matchesStarter && matchesPanel
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Grouping by Panel for the Interactive Panel Explorer
    val panelsSummary: StateFlow<List<PanelSummary>> = allCircuits.combine(_searchQuery) { circuits, query ->
        val distinctCircuits = circuits.distinctBy { "${it.circuitId}_${it.panelNo}" }
        val filtered = if (query.isBlank()) {
            distinctCircuits
        } else {
            val q = query.trim().lowercase()
            distinctCircuits.filter {
                it.circuitId.lowercase().contains(q) ||
                        it.panelNo.lowercase().contains(q) ||
                        it.motorDescription.lowercase().contains(q)
            }
        }
        filtered.groupBy { it.panelNo }
            .map { (panelNo, panelCircuits) ->
                PanelSummary(
                    panelNo = panelNo,
                    totalCount = panelCircuits.size,
                    frontCount = panelCircuits.count { it.panelSide.equals("Front Side", ignoreCase = true) },
                    backCount = panelCircuits.count { it.panelSide.equals("Back Side", ignoreCase = true) },
                    circuits = panelCircuits
                )
            }
            .sortedBy { it.panelNo }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun onSearchQueryChange(newQuery: String) {
        _searchQuery.value = newQuery
    }

    fun setSideFilter(side: String) {
        _selectedSideFilter.value = side
    }

    fun setStarterFilter(starter: String) {
        _selectedStarterFilter.value = starter
    }

    fun setPanelFilter(panel: String) {
        _selectedPanelFilter.value = panel
    }

    fun setSelectedTab(index: Int) {
        _selectedTab.value = index
    }

    fun selectCircuitForDetail(circuit: MotorCircuit?) {
        _selectedCircuitForDetail.value = circuit
    }

    fun toggleLanguage() {
        setBengali(!_isBengali.value)
    }

    fun setBengali(bengali: Boolean) {
        _isBengali.value = bengali
        uiPrefs.edit().putBoolean(KEY_IS_BENGALI, bengali).apply()
    }

    fun toggleTheme() {
        setDarkTheme(!_isDarkTheme.value)
    }

    fun setDarkTheme(isDark: Boolean) {
        _isDarkTheme.value = isDark
        uiPrefs.edit().putBoolean(KEY_IS_DARK_THEME, isDark).apply()
    }

    fun toggleSearchBar() {
        _isSearchOpen.value = !_isSearchOpen.value
    }

    fun setSearchBarOpen(open: Boolean) {
        _isSearchOpen.value = open
    }

    fun openAddCircuitDialog() {
        _circuitToEdit.value = null
        _isAddEditOpen.value = true
    }

    fun openEditCircuitDialog(circuit: MotorCircuit) {
        _circuitToEdit.value = circuit
        _isAddEditOpen.value = true
    }

    fun closeAddEditDialog() {
        _isAddEditOpen.value = false
        _circuitToEdit.value = null
    }

    fun toggleFavorite(circuit: MotorCircuit) {
        viewModelScope.launch {
            repository.toggleFavorite(circuit.id, circuit.isFavorite)
            if (_selectedCircuitForDetail.value?.id == circuit.id) {
                _selectedCircuitForDetail.value = circuit.copy(isFavorite = !circuit.isFavorite)
            }
        }
    }

    fun saveUserNotes(circuitId: Int, notes: String) {
        viewModelScope.launch {
            repository.updateNotes(circuitId, notes)
            if (_selectedCircuitForDetail.value?.id == circuitId) {
                _selectedCircuitForDetail.value = _selectedCircuitForDetail.value?.copy(userNotes = notes)
            }
        }
    }

    fun saveCircuit(circuit: MotorCircuit) {
        viewModelScope.launch {
            repository.saveCircuit(circuit)
            closeAddEditDialog()
            if (_selectedCircuitForDetail.value?.id == circuit.id) {
                _selectedCircuitForDetail.value = circuit
            }
        }
    }

    fun deleteCircuit(circuit: MotorCircuit) {
        viewModelScope.launch {
            repository.deleteCircuit(circuit)
            if (_selectedCircuitForDetail.value?.id == circuit.id) {
                _selectedCircuitForDetail.value = null
            }
        }
    }

    fun clearAllFilters() {
        _searchQuery.value = ""
        _selectedSideFilter.value = "All"
        _selectedStarterFilter.value = "All"
        _selectedPanelFilter.value = "All"
    }

    private val _isSyncSheetOpen = MutableStateFlow(false)
    val isSyncSheetOpen: StateFlow<Boolean> = _isSyncSheetOpen.asStateFlow()

    fun openSyncSheet() {
        _isSyncSheetOpen.value = true
    }

    fun closeSyncSheet() {
        _isSyncSheetOpen.value = false
    }

    fun syncNow(force: Boolean = true) {
        viewModelScope.launch {
            syncManager.fetchAndMerge(force = force) { remoteCircuits ->
                repository.mergeSyncedCircuits(remoteCircuits)
            }
        }
    }

    fun saveSyncUrl(rawUrl: String): Boolean {
        val normalized = syncManager.saveRemoteUrl(rawUrl) ?: return false
        if (normalized.isNotBlank()) {
            syncNow(force = true)
        }
        return true
    }

    suspend fun buildExportJson(): String {
        val circuits = repository.getAllCircuitsSnapshot()
        val iso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(Date())
        return CircuitSyncParser.toJson(circuits, iso)
    }

    suspend fun buildExportCsv(): String {
        val circuits = repository.getAllCircuitsSnapshot()
        return CircuitSyncParser.toCsv(circuits)
    }

    companion object {
        private const val UI_PREFS_NAME = "motor_ui_prefs"
        private const val KEY_IS_BENGALI = "is_bengali"
        private const val KEY_IS_DARK_THEME = "is_dark_theme"
    }
}

package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ManageSearch
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.ElectricMeter
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.MotorCircuit
import com.example.data.sync.SyncStatusState
import com.example.ui.components.AddEditCircuitDialog
import com.example.ui.components.CircuitDetailModal
import com.example.ui.components.MotorCard
import com.example.ui.components.PanelExplorerView
import com.example.ui.components.StatsDashboardView
import com.example.ui.components.SyncSettingsModal
import com.example.ui.theme.ColorBackSide
import com.example.ui.theme.ColorFrontSide
import com.example.ui.theme.ColorReverseForward
import com.example.ui.theme.ColorStarDelta
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.MotorViewModel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: MotorViewModel = viewModel()
            val isDarkTheme by viewModel.isDarkTheme.collectAsState()
            MyApplicationTheme(darkTheme = isDarkTheme) {
                MotorTrackerApp(viewModel = viewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MotorTrackerApp(viewModel: MotorViewModel = viewModel()) {
    val allCircuits by viewModel.allCircuits.collectAsState()
    val filteredCircuits by viewModel.filteredCircuits.collectAsState()
    val favoriteCircuits by viewModel.favoriteCircuits.collectAsState()
    val panelsSummary by viewModel.panelsSummary.collectAsState()

    val searchQuery by viewModel.searchQuery.collectAsState()
    val isSearchOpen by viewModel.isSearchOpen.collectAsState()
    val sideFilter by viewModel.selectedSideFilter.collectAsState()
    val starterFilter by viewModel.selectedStarterFilter.collectAsState()
    val panelFilter by viewModel.selectedPanelFilter.collectAsState()
    val selectedTab by viewModel.selectedTab.collectAsState()

    val selectedCircuit by viewModel.selectedCircuitForDetail.collectAsState()
    val isAddEditOpen by viewModel.isAddEditOpen.collectAsState()
    val circuitToEdit by viewModel.circuitToEdit.collectAsState()
    val isBengali by viewModel.isBengali.collectAsState()
    val isDarkTheme by viewModel.isDarkTheme.collectAsState()
    val syncState by viewModel.syncState.collectAsState()
    val isSyncSheetOpen by viewModel.isSyncSheetOpen.collectAsState()

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val searchFocusRequester = remember { FocusRequester() }

    val isAnyFilterActive = searchQuery.isNotBlank() || sideFilter != "All" || starterFilter != "All" || panelFilter != "All"

    // Close drawer or search bar cleanly on system back
    BackHandler(enabled = drawerState.isOpen) {
        scope.launch { drawerState.close() }
    }
    BackHandler(enabled = !drawerState.isOpen && isSearchOpen) {
        viewModel.setSearchBarOpen(false)
    }
    BackHandler(
        enabled = !drawerState.isOpen &&
            !isSearchOpen &&
            selectedCircuit == null &&
            !isAddEditOpen &&
            !isSyncSheetOpen &&
            selectedTab != 0
    ) {
        viewModel.setSelectedTab(0)
    }

    LaunchedEffect(isSearchOpen) {
        if (isSearchOpen) {
            searchFocusRequester.requestFocus()
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            AppMenuDrawerContent(
                isBengali = isBengali,
                isDarkTheme = isDarkTheme,
                syncState = syncState,
                totalCircuits = allCircuits.size,
                onOpenSync = {
                    scope.launch {
                        drawerState.close()
                        viewModel.openSyncSheet()
                    }
                },
                onSelectLanguage = { bengali ->
                    viewModel.setBengali(bengali)
                },
                onSelectTheme = { dark ->
                    viewModel.setDarkTheme(dark)
                },
                onClose = {
                    scope.launch { drawerState.close() }
                }
            )
        }
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    navigationIcon = {
                        IconButton(
                            onClick = { scope.launch { drawerState.open() } },
                            modifier = Modifier.testTag("open_menu_btn")
                        ) {
                            BadgedBox(
                                badge = {
                                    if (syncState.isSyncing || syncState.statusCode == "error") {
                                        Badge(
                                            containerColor = if (syncState.statusCode == "error") {
                                                MaterialTheme.colorScheme.error
                                            } else {
                                                MaterialTheme.colorScheme.primary
                                            }
                                        )
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Menu,
                                    contentDescription = if (isBengali) "মেনু খুলুন" else "Open Menu",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    },
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                                modifier = Modifier.size(40.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_mgi_logo),
                                    contentDescription = "MGI Logo",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(2.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = if (isBengali) "পিএম-৪ মোটর ট্র্যাকার" else "PM-4 Motor Tracker",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (isBengali) "ইলেকট্রিক্যাল কন্ট্রোল রুম" else "Electrical Control Room Register",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
            },
            bottomBar = {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 6.dp
                ) {
                    // Tab 0: Circuits Search & List
                    NavigationBarItem(
                        selected = selectedTab == 0,
                        onClick = { viewModel.setSelectedTab(0) },
                        icon = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ManageSearch,
                                contentDescription = "Circuits"
                            )
                        },
                        label = { Text(if (isBengali) "সার্কিট" else "Circuits", fontSize = 12.sp) },
                        modifier = Modifier.testTag("tab_circuits")
                    )

                    // Tab 1: Panel Racks Explorer
                    NavigationBarItem(
                        selected = selectedTab == 1,
                        onClick = { viewModel.setSelectedTab(1) },
                        icon = {
                            Icon(
                                imageVector = Icons.Default.MeetingRoom,
                                contentDescription = "Panels"
                            )
                        },
                        label = { Text(if (isBengali) "প্যানেলসমূহ" else "Panels", fontSize = 12.sp) },
                        modifier = Modifier.testTag("tab_panels")
                    )

                    // Tab 2: Pinned / Favorites
                    NavigationBarItem(
                        selected = selectedTab == 2,
                        onClick = { viewModel.setSelectedTab(2) },
                        icon = {
                            BadgedBox(
                                badge = {
                                    if (favoriteCircuits.isNotEmpty()) {
                                        Badge { Text("${favoriteCircuits.size}") }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = if (selectedTab == 2) Icons.Default.Bookmark else Icons.Outlined.BookmarkBorder,
                                    contentDescription = "Favorites"
                                )
                            }
                        },
                        label = { Text(if (isBengali) "সংরক্ষিত" else "Saved", fontSize = 12.sp) },
                        modifier = Modifier.testTag("tab_favorites")
                    )

                    // Tab 3: Control Room Stats & Distribution
                    NavigationBarItem(
                        selected = selectedTab == 3,
                        onClick = { viewModel.setSelectedTab(3) },
                        icon = {
                            Icon(
                                imageVector = Icons.Default.Speed,
                                contentDescription = "Stats"
                            )
                        },
                        label = { Text(if (isBengali) "পরিসংখ্যান" else "Stats", fontSize = 12.sp) },
                        modifier = Modifier.testTag("tab_stats")
                    )
                }
            },
            floatingActionButton = {
                if (selectedTab == 0 || selectedTab == 1) {
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.imePadding()
                    ) {
                        // Search bar expanded right next to Search icon above the + button
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AnimatedVisibility(
                                visible = isSearchOpen,
                                enter = fadeIn() + slideInHorizontally(initialOffsetX = { it / 2 }),
                                exit = fadeOut() + slideOutHorizontally(targetOffsetX = { it / 2 })
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    shadowElevation = 6.dp,
                                    tonalElevation = 4.dp,
                                    color = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier
                                        .widthIn(min = 210.dp, max = 280.dp)
                                        .testTag("floating_search_container")
                                ) {
                                    OutlinedTextField(
                                        value = searchQuery,
                                        onValueChange = { viewModel.onSearchQueryChange(it) },
                                        placeholder = {
                                            Text(
                                                text = if (isBengali) "মোটর / প্যানেল খুঁজুন..." else "Search ID, Panel, Name...",
                                                maxLines = 1
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Default.Search,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        },
                                        trailingIcon = {
                                            if (searchQuery.isNotEmpty()) {
                                                IconButton(
                                                    onClick = { viewModel.onSearchQueryChange("") },
                                                    modifier = Modifier.testTag("clear_search_btn")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Close,
                                                        contentDescription = "Clear"
                                                    )
                                                }
                                            }
                                        },
                                        singleLine = true,
                                        shape = RoundedCornerShape(16.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                                            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .focusRequester(searchFocusRequester)
                                            .testTag("main_search_input")
                                    )
                                }
                            }

                            FloatingActionButton(
                                onClick = { viewModel.toggleSearchBar() },
                                containerColor = if (isSearchOpen || searchQuery.isNotBlank()) {
                                    MaterialTheme.colorScheme.tertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.secondaryContainer
                                },
                                contentColor = if (isSearchOpen || searchQuery.isNotBlank()) {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                },
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.testTag("fab_search_circuit")
                            ) {
                                BadgedBox(
                                    badge = {
                                        if (!isSearchOpen && searchQuery.isNotBlank()) {
                                            Badge(containerColor = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = if (isSearchOpen) Icons.Default.Close else Icons.Default.Search,
                                        contentDescription = if (isBengali) "সার্চ করুন" else "Search Circuits"
                                    )
                                }
                            }
                        }

                        // Add Circuit FAB (+)
                        FloatingActionButton(
                            onClick = { viewModel.openAddCircuitDialog() },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.testTag("fab_add_circuit")
                        ) {
                            Icon(imageVector = Icons.Default.Add, contentDescription = "Add Circuit")
                        }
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
                    0 -> {
                        CircuitsListScreen(
                            circuits = filteredCircuits,
                            searchQuery = searchQuery,
                            sideFilter = sideFilter,
                            starterFilter = starterFilter,
                            isAnyFilterActive = isAnyFilterActive,
                            isBengali = isBengali,
                            onClearSearch = { viewModel.onSearchQueryChange("") },
                            onSideFilterChange = { viewModel.setSideFilter(it) },
                            onStarterFilterChange = { viewModel.setStarterFilter(it) },
                            onClearFilters = { viewModel.clearAllFilters() },
                            onCircuitClick = { viewModel.selectCircuitForDetail(it) },
                            onToggleFavorite = { viewModel.toggleFavorite(it) }
                        )
                    }
                    1 -> {
                        PanelExplorerView(
                            panels = panelsSummary,
                            isBengali = isBengali,
                            onCircuitClick = { viewModel.selectCircuitForDetail(it) },
                            onToggleFavorite = { viewModel.toggleFavorite(it) }
                        )
                    }
                    2 -> {
                        FavoritesScreen(
                            favorites = favoriteCircuits,
                            isBengali = isBengali,
                            onCircuitClick = { viewModel.selectCircuitForDetail(it) },
                            onToggleFavorite = { viewModel.toggleFavorite(it) }
                        )
                    }
                    3 -> {
                        StatsDashboardView(
                            circuits = allCircuits,
                            isBengali = isBengali,
                            onFilterByStarter = { starter ->
                                viewModel.setStarterFilter(starter)
                                viewModel.setSelectedTab(0)
                            }
                        )
                    }
                }

                // Circuit Detail Modal
                selectedCircuit?.let { circuit ->
                    CircuitDetailModal(
                        circuit = circuit,
                        isBengali = isBengali,
                        onDismiss = { viewModel.selectCircuitForDetail(null) },
                        onToggleFavorite = { viewModel.toggleFavorite(circuit) },
                        onSaveNotes = { notes -> viewModel.saveUserNotes(circuit.id, notes) },
                        onEdit = { viewModel.openEditCircuitDialog(circuit) },
                        onDelete = { viewModel.deleteCircuit(circuit) }
                    )
                }

                // Add / Edit Circuit Dialog
                if (isAddEditOpen) {
                    AddEditCircuitDialog(
                        circuitToEdit = circuitToEdit,
                        isBengali = isBengali,
                        onDismiss = { viewModel.closeAddEditDialog() },
                        onSave = { updatedCircuit -> viewModel.saveCircuit(updatedCircuit) }
                    )
                }

                // Auto-Sync & Export Bottom Sheet
                if (isSyncSheetOpen) {
                    SyncSettingsModal(
                        syncState = syncState,
                        totalCircuits = allCircuits.size,
                        isBengali = isBengali,
                        onDismiss = { viewModel.closeSyncSheet() },
                        onSyncNow = { viewModel.syncNow(force = true) },
                        onSaveUrl = { url -> viewModel.saveSyncUrl(url) },
                        onBuildJsonExport = { viewModel.buildExportJson() },
                        onBuildCsvExport = { viewModel.buildExportCsv() }
                    )
                }
            }
        }
    }
}

@Composable
private fun AppMenuDrawerContent(
    isBengali: Boolean,
    isDarkTheme: Boolean,
    syncState: SyncStatusState,
    totalCircuits: Int,
    onOpenSync: () -> Unit,
    onSelectLanguage: (Boolean) -> Unit,
    onSelectTheme: (Boolean) -> Unit,
    onClose: () -> Unit
) {
    val syncIcon = when (syncState.statusCode) {
        "updated", "up_to_date" -> Icons.Default.CloudDone
        "offline" -> Icons.Default.CloudOff
        "error" -> Icons.Default.ErrorOutline
        else -> Icons.Default.CloudSync
    }
    val syncTint = when (syncState.statusCode) {
        "updated", "up_to_date" -> ColorStarDelta
        "offline" -> ColorBackSide
        "error" -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.primary
    }
    val syncSubtitle = when {
        syncState.isSyncing -> if (isBengali) "আপডেট যাচাই করা হচ্ছে..." else "Checking for updates..."
        syncState.statusCode == "updated" || syncState.statusCode == "up_to_date" ->
            if (isBengali) "সর্বশেষ তথ্য আপডেট আছে" else "Up to date"
        syncState.statusCode == "offline" ->
            if (isBengali) "অফলাইন মোড (নেট পেলে আপডেট হবে)" else "Offline mode"
        syncState.statusCode == "error" ->
            if (isBengali) "সিঙ্ক সমস্যা — দেখতে ট্যাপ করুন" else "Sync issue — tap to view"
        else ->
            if (isBengali) "অটো-সিঙ্ক ও ডেটা ম্যানেজ করুন" else "Manage auto-sync & exports"
    }

    ModalDrawerSheet(
        modifier = Modifier
            .widthIn(max = 310.dp)
            .testTag("app_menu_drawer"),
        drawerContainerColor = MaterialTheme.colorScheme.surface
    ) {
        // Drawer Header with MGI 50 Years cover photo
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp)
                .background(Color(0xFF061426))
        ) {
            Image(
                painter = painterResource(id = R.drawable.bg_drawer_cover),
                contentDescription = "MGI 50 Years Cover",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0x2E020617),
                                Color(0x80020617),
                                Color(0xD6020617)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Surface(
                        shape = RoundedCornerShape(13.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                        modifier = Modifier.size(54.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_mgi_logo),
                            contentDescription = "MGI Logo",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(3.dp)
                        )
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0x6B020617))
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = if (isBengali) "মেনু বন্ধ করুন" else "Close Menu",
                            tint = Color.White
                        )
                    }
                }
                Column {
                    Text(
                        text = if (isBengali) "পিএম-৪ মোটর ট্র্যাকার" else "PM-4 Motor Tracker",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                    Text(
                        text = if (isBengali) "ইলেকট্রিক্যাল কন্ট্রোল রুম • v1.3" else "Electrical Control Room • v1.3",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.9f)
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Option 1: Auto-Sync & Data Update (moved from top-right)
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onOpenSync)
                    .testTag("menu_sync_item")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (syncState.isSyncing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            strokeWidth = 2.5.dp
                        )
                    } else {
                        Icon(
                            imageVector = syncIcon,
                            contentDescription = null,
                            tint = syncTint,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isBengali) "অটো-সিঙ্ক ও ডেটা আপডেট" else "Auto-Sync & Data Update",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = syncSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            HorizontalDivider()

            // Option 2: Language Switcher (English default, Bengali optional)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Language,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isBengali) "ভাষা (Language)" else "Language",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilterChip(
                        selected = !isBengali,
                        onClick = { onSelectLanguage(false) },
                        label = {
                            Text(
                                text = "English",
                                fontWeight = if (!isBengali) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("menu_lang_english")
                    )
                    FilterChip(
                        selected = isBengali,
                        onClick = { onSelectLanguage(true) },
                        label = {
                            Text(
                                text = "বাংলা",
                                fontWeight = if (isBengali) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("menu_lang_bengali")
                    )
                }
            }

            HorizontalDivider()

            // Option 3: Theme Switcher (Light Mode / Dark Mode)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (isDarkTheme) Icons.Default.DarkMode else Icons.Default.LightMode,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isBengali) "থিম (Theme)" else "Theme",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilterChip(
                        selected = !isDarkTheme,
                        onClick = { onSelectTheme(false) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.LightMode,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        label = {
                            Text(
                                text = if (isBengali) "লাইট মোড" else "Light",
                                fontWeight = if (!isDarkTheme) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("menu_theme_light")
                    )
                    FilterChip(
                        selected = isDarkTheme,
                        onClick = { onSelectTheme(true) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.DarkMode,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        label = {
                            Text(
                                text = if (isBengali) "ডার্ক মোড" else "Dark",
                                fontWeight = if (isDarkTheme) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("menu_theme_dark")
                    )
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        HorizontalDivider()
        Text(
            text = if (isBengali) "মোট সংরক্ষিত সার্কিট: $totalCircuits টি" else "Total circuits stored: $totalCircuits",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)
        )
    }
}

@Composable
fun CircuitsListScreen(
    circuits: List<MotorCircuit>,
    searchQuery: String,
    sideFilter: String,
    starterFilter: String,
    isAnyFilterActive: Boolean,
    isBengali: Boolean,
    onClearSearch: () -> Unit,
    onSideFilterChange: (String) -> Unit,
    onStarterFilterChange: (String) -> Unit,
    onClearFilters: () -> Unit,
    onCircuitClick: (MotorCircuit) -> Unit,
    onToggleFavorite: (MotorCircuit) -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val frontTint = if (isDark) Color(0xFF38BDF8) else ColorFrontSide
    val backTint = if (isDark) Color(0xFFFBBF24) else ColorBackSide
    val revTint = if (isDark) Color(0xFF2DD4BF) else ColorReverseForward
    val listState = rememberLazyListState()

    LaunchedEffect(searchQuery, sideFilter, starterFilter) {
        if (circuits.isNotEmpty()) {
            listState.scrollToItem(0)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Filter Chips Row (Side, Starter Type, and Reset)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // All Chip
            FilterChip(
                selected = sideFilter == "All" && starterFilter == "All" && searchQuery.isBlank(),
                onClick = onClearFilters,
                label = { Text(if (isBengali) "সকল সার্কিট" else "All Circuits") }
            )

            // Front Side Chip
            FilterChip(
                selected = sideFilter == "Front Side",
                onClick = {
                    onSideFilterChange(if (sideFilter == "Front Side") "All" else "Front Side")
                },
                label = { Text(if (isBengali) "সামনের দিক (Front)" else "Front Side") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = frontTint.copy(alpha = 0.2f),
                    selectedLabelColor = frontTint
                )
            )

            // Back Side Chip
            FilterChip(
                selected = sideFilter == "Back Side",
                onClick = {
                    onSideFilterChange(if (sideFilter == "Back Side") "All" else "Back Side")
                },
                label = { Text(if (isBengali) "পেছনের দিক (Back)" else "Back Side") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = backTint.copy(alpha = 0.2f),
                    selectedLabelColor = backTint
                )
            )

            // Starters: VFD
            FilterChip(
                selected = starterFilter == "VFD",
                onClick = {
                    onStarterFilterChange(if (starterFilter == "VFD") "All" else "VFD")
                },
                label = { Text("VFD") }
            )

            // Starters: Star-Delta
            FilterChip(
                selected = starterFilter == "Star-Delta",
                onClick = {
                    onStarterFilterChange(if (starterFilter == "Star-Delta") "All" else "Star-Delta")
                },
                label = { Text("Star-Delta") }
            )

            // Starters: DOL
            FilterChip(
                selected = starterFilter == "DOL",
                onClick = {
                    onStarterFilterChange(if (starterFilter == "DOL") "All" else "DOL")
                },
                label = { Text("DOL") }
            )

            // Starters: Soft Starter
            FilterChip(
                selected = starterFilter == "Soft Starter",
                onClick = {
                    onStarterFilterChange(if (starterFilter == "Soft Starter") "All" else "Soft Starter")
                },
                label = { Text(if (isBengali) "সফট স্টার্টার" else "Soft Starter") }
            )

            // Starters: Reverse/Forward
            FilterChip(
                selected = starterFilter == "Reverse/Forward",
                onClick = {
                    onStarterFilterChange(if (starterFilter == "Reverse/Forward") "All" else "Reverse/Forward")
                },
                label = { Text(if (isBengali) "রিভার্স/ফরওয়ার্ড" else "Reverse/Forward") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = revTint.copy(alpha = 0.2f),
                    selectedLabelColor = revTint
                )
            )

            if (isAnyFilterActive) {
                FilterChip(
                    selected = false,
                    onClick = onClearFilters,
                    label = { Text(if (isBengali) "রিসেট ✕" else "Reset ✕") }
                )
            }
        }

        // Count Banner + Active Search Chip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${circuits.size} ${if (isBengali) "টি সার্কিট পাওয়া গেছে" else "circuits found"}",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (searchQuery.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onClearSearch)
                        .testTag("active_search_chip")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "\"$searchQuery\"",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Clear search",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }

        // Circuit Cards List
        if (circuits.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        modifier = Modifier.size(56.dp),
                        tint = MaterialTheme.colorScheme.outlineVariant
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = if (isBengali) "কোন সার্কিট খুঁজে পাওয়া যায়নি" else "No matching circuits found",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (isBengali) "মোটর আইডি অথবা প্যানেল নম্বর পরিবর্তন করে পুনরায় চেষ্টা করুন"
                        else "Try a different motor ID, panel number or clear active filters",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 152.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(circuits, key = { it.id }) { circuit ->
                    MotorCard(
                        circuit = circuit,
                        isBengali = isBengali,
                        onClick = { onCircuitClick(circuit) },
                        onToggleFavorite = { onToggleFavorite(circuit) }
                    )
                }
            }
        }
    }
}

@Composable
fun FavoritesScreen(
    favorites: List<MotorCircuit>,
    isBengali: Boolean,
    onCircuitClick: (MotorCircuit) -> Unit,
    onToggleFavorite: (MotorCircuit) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Bookmark,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = if (isBengali) "সংরক্ষিত ও পিন করা সার্কিট" else "Pinned & Bookmarked Circuits",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Text(
                        text = if (isBengali) "চলতি শিফটের তদারকি বা নিয়মিত পরিদর্শনের জন্য সার্কিট পিন করে রাখুন"
                        else "Pin circuits for quick access during shifts or regular maintenance",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                    )
                }
            }
        }

        if (favorites.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Outlined.BookmarkBorder,
                        contentDescription = null,
                        modifier = Modifier.size(56.dp),
                        tint = MaterialTheme.colorScheme.outlineVariant
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = if (isBengali) "কোন সংরক্ষিত সার্কিট নেই" else "No pinned circuits",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (isBengali) "সার্কিট কার্ডের বুকমার্ক আইকনে ক্লিক করে পিন করুন"
                        else "Tap the bookmark icon on any motor card to pin it here",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(favorites, key = { it.id }) { circuit ->
                    MotorCard(
                        circuit = circuit,
                        isBengali = isBengali,
                        onClick = { onCircuitClick(circuit) },
                        onToggleFavorite = { onToggleFavorite(circuit) }
                    )
                }
            }
        }
    }
}

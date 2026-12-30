package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.MotorCircuit
import com.example.ui.theme.ColorBackSide
import com.example.ui.theme.ColorBackSideContainer
import com.example.ui.theme.ColorFrontSide
import com.example.ui.theme.ColorFrontSideContainer
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.viewmodel.PanelSummary

@Composable
fun PanelExplorerView(
    panels: List<PanelSummary>,
    isBengali: Boolean,
    onCircuitClick: (MotorCircuit) -> Unit,
    onToggleFavorite: (MotorCircuit) -> Unit,
    modifier: Modifier = Modifier
) {
    var filterText by remember { mutableStateOf("") }
    var expandedPanelNo by remember { mutableStateOf<String?>(null) }

    val displayedPanels = remember(panels, filterText) {
        if (filterText.isBlank()) {
            panels
        } else {
            val q = filterText.trim().lowercase()
            panels.filter {
                it.panelNo.lowercase().contains(q) ||
                        it.circuits.any { c -> c.circuitId.lowercase().contains(q) || c.motorDescription.lowercase().contains(q) }
            }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Quick Panel Filter search bar
        OutlinedTextField(
            value = filterText,
            onValueChange = { filterText = it },
            placeholder = { Text(if (isBengali) "প্যানেল নম্বর দিয়ে ফিল্টার করুন (e.g. Panel-01)..." else "Filter panels (e.g. Panel-01)...") },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .testTag("panel_filter_search"),
            shape = RoundedCornerShape(12.dp),
            singleLine = true
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 152.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isBengali) "কন্ট্রোল রুমের প্যানেলসমূহ (${displayedPanels.size} টি)" else "Control Room Panels (${displayedPanels.size})",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (isBengali) "প্যানেলে ক্লিক করে সার্কিট দেখুন" else "Tap panel to view slots",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            items(displayedPanels, key = { it.panelNo }) { panel ->
                val isExpanded = expandedPanelNo == panel.panelNo

                PanelRackCard(
                    panel = panel,
                    isExpanded = isExpanded,
                    isBengali = isBengali,
                    onToggleExpand = {
                        expandedPanelNo = if (isExpanded) null else panel.panelNo
                    },
                    onCircuitClick = onCircuitClick,
                    onToggleFavorite = onToggleFavorite
                )
            }
        }
    }
}

@Composable
fun PanelRackCard(
    panel: PanelSummary,
    isExpanded: Boolean,
    isBengali: Boolean,
    onToggleExpand: () -> Unit,
    onCircuitClick: (MotorCircuit) -> Unit,
    onToggleFavorite: (MotorCircuit) -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onToggleExpand)
            .testTag("panel_card_${panel.panelNo}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.MeetingRoom,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = panel.panelNo,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${if (isBengali) "মোট সার্কিট:" else "Total Circuits:"} ${panel.totalCount}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                val isDark = LocalIsDarkTheme.current
                val frontColor = if (isDark) androidx.compose.ui.graphics.Color(0xFF38BDF8) else ColorFrontSide
                val frontBg = if (isDark) androidx.compose.ui.graphics.Color(0xFF38BDF8).copy(alpha = 0.2f) else ColorFrontSideContainer
                val backColor = if (isDark) androidx.compose.ui.graphics.Color(0xFFFBBF24) else ColorBackSide
                val backBg = if (isDark) androidx.compose.ui.graphics.Color(0xFFFBBF24).copy(alpha = 0.2f) else ColorBackSideContainer

                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Front Count Badge
                    if (panel.frontCount > 0) {
                        Surface(
                            color = frontBg,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "${if (isBengali) "সামনে" else "Front"} ${panel.frontCount}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = frontColor,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    // Back Count Badge
                    if (panel.backCount > 0) {
                        Surface(
                            color = backBg,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "${if (isBengali) "পেছনে" else "Back"} ${panel.backCount}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = backColor,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Icon(
                        imageVector = if (isExpanded) Icons.Default.ExpandMore else Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                ) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                    val frontCircuits = panel.circuits.filter { it.panelSide.equals("Front Side", ignoreCase = true) }
                    val backCircuits = panel.circuits.filter { it.panelSide.equals("Back Side", ignoreCase = true) }

                    if (frontCircuits.isNotEmpty()) {
                        Text(
                            text = if (isBengali) "🔹 সামনের দিক (Front Side):" else "🔹 Front Side Circuits:",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = ColorFrontSide,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                        frontCircuits.forEach { circuit ->
                            MotorCard(
                                circuit = circuit,
                                isBengali = isBengali,
                                onClick = { onCircuitClick(circuit) },
                                onToggleFavorite = { onToggleFavorite(circuit) },
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                        }
                    }

                    if (backCircuits.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (isBengali) "🔸 পেছনের দিক (Back Side):" else "🔸 Back Side Circuits:",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = ColorBackSide,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                        backCircuits.forEach { circuit ->
                            MotorCard(
                                circuit = circuit,
                                isBengali = isBengali,
                                onClick = { onCircuitClick(circuit) },
                                onToggleFavorite = { onToggleFavorite(circuit) },
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

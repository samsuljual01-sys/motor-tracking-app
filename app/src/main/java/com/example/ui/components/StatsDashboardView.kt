package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ElectricMeter
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.MotorCircuit
import com.example.ui.theme.ColorBackSide
import com.example.ui.theme.ColorDol
import com.example.ui.theme.ColorFrontSide
import com.example.ui.theme.ColorReverseForward
import com.example.ui.theme.ColorSoftStarter
import com.example.ui.theme.ColorStarDelta
import com.example.ui.theme.ColorVfd

@Composable
fun StatsDashboardView(
    circuits: List<MotorCircuit>,
    isBengali: Boolean,
    onFilterByStarter: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val totalCircuits = circuits.size
    val totalPanels = circuits.map { it.panelNo }.distinct().size
    val frontCount = circuits.count { it.panelSide.equals("Front Side", ignoreCase = true) }
    val backCount = circuits.count { it.panelSide.equals("Back Side", ignoreCase = true) }

    val vfdCount = circuits.count { it.starterType.equals("VFD", ignoreCase = true) }
    val starDeltaCount = circuits.count { it.starterType.equals("Star-Delta", ignoreCase = true) }
    val dolCount = circuits.count { it.starterType.equals("DOL", ignoreCase = true) }
    val softStarterCount = circuits.count { it.starterType.contains("Soft", ignoreCase = true) }
    val reverseForwardCount = circuits.count { it.starterType.contains("Reverse", ignoreCase = true) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero Header
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.ElectricMeter,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = if (isBengali) "পিএম-৪ ইলেকট্রিক্যাল কন্ট্রোল রুম" else "PM-4 Electrical Control Room",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = if (isBengali) "মোটর সার্কিট ট্র্যাকিং রেজিস্টার" else "Motor Circuit Tracking Register",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                        )
                    }
                }
            }
        }

        // Summary Metric Cards (2x2 Grid)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MetricBox(
                title = if (isBengali) "মোট সার্কিট" else "Total Circuits",
                value = "$totalCircuits",
                subtitle = if (isBengali) "কন্ট্রোল রুমে সক্রিয়" else "Active in Room",
                icon = Icons.Default.Bolt,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f)
            )
            MetricBox(
                title = if (isBengali) "মোট প্যানেল" else "Total Panels",
                value = "$totalPanels",
                subtitle = "Panel-01 to Panel-54",
                icon = Icons.Default.MeetingRoom,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MetricBox(
                title = if (isBengali) "সামনের দিক (Front)" else "Front Side Slots",
                value = "$frontCount",
                subtitle = "${if (totalCircuits > 0) (frontCount * 100 / totalCircuits) else 0}% of circuits",
                icon = Icons.Default.Speed,
                color = ColorFrontSide,
                modifier = Modifier.weight(1f)
            )
            MetricBox(
                title = if (isBengali) "পেছনের দিক (Back)" else "Back Side Slots",
                value = "$backCount",
                subtitle = "${if (totalCircuits > 0) (backCount * 100 / totalCircuits) else 0}% of circuits",
                icon = Icons.Default.Speed,
                color = ColorBackSide,
                modifier = Modifier.weight(1f)
            )
        }

        // Starter Type Distribution
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = if (isBengali) "স্টার্টার টাইপ পরিসংখ্যান (ক্লিক করে ফিল্টার করুন)" else "Starter Types Distribution (Tap to filter)",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(14.dp))

                StarterStatRow(
                    name = "VFD (Variable Frequency Drive)",
                    count = vfdCount,
                    total = totalCircuits,
                    color = ColorVfd,
                    onClick = { onFilterByStarter("VFD") }
                )

                StarterStatRow(
                    name = "Star-Delta (স্টার-ডেল্টা)",
                    count = starDeltaCount,
                    total = totalCircuits,
                    color = ColorStarDelta,
                    onClick = { onFilterByStarter("Star-Delta") }
                )

                StarterStatRow(
                    name = "DOL (Direct-On-Line)",
                    count = dolCount,
                    total = totalCircuits,
                    color = ColorDol,
                    onClick = { onFilterByStarter("DOL") }
                )

                StarterStatRow(
                    name = "Soft Starter (সফট স্টার্টার)",
                    count = softStarterCount,
                    total = totalCircuits,
                    color = ColorSoftStarter,
                    onClick = { onFilterByStarter("Soft Starter") }
                )

                StarterStatRow(
                    name = "Reverse/Forward (রিভার্স/ফরওয়ার্ড)",
                    count = reverseForwardCount,
                    total = totalCircuits,
                    color = ColorReverseForward,
                    onClick = { onFilterByStarter("Reverse/Forward") }
                )
            }
        }

        // Info Tips Card
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = if (isBengali) "দ্রুত অনুসন্ধানের নির্দেশিকা:" else "Quick Search Tip:",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (isBengali)
                            "সার্চ বক্সে মোটর আইডি (যেমন P362M, J361, V812), প্যানেল নম্বর (যেমন Panel-01) অথবা মোটরের কাজ (যেমন shower pump, fan, refiner) লিখে সরাসরি খুঁজুন।"
                        else
                            "Type circuit ID (e.g. P362M, J361, V812), panel number (e.g. Panel-01), or motor keyword (e.g. shower pump, fan, refiner) to find any circuit instantly.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun MetricBox(
    title: String,
    value: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun StarterStatRow(
    name: String,
    count: Int,
    total: Int,
    color: Color,
    onClick: () -> Unit
) {
    val progress = if (total > 0) count.toFloat() / total.toFloat() else 0f

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = name,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "$count টি (${(progress * 100).toInt()}%)",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = color
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = color,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )
    }
}

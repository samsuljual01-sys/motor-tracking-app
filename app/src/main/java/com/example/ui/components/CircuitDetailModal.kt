package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ElectricMeter
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.MotorCircuit
import com.example.ui.theme.ColorBackSide
import com.example.ui.theme.ColorBackSideContainer
import com.example.ui.theme.ColorFrontSide
import com.example.ui.theme.ColorFrontSideContainer
import com.example.ui.theme.LocalIsDarkTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CircuitDetailModal(
    circuit: MotorCircuit,
    isBengali: Boolean,
    onDismiss: () -> Unit,
    onToggleFavorite: () -> Unit,
    onSaveNotes: (String) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var notesText by remember(circuit.id) { mutableStateOf(circuit.userNotes) }
    var isNotesEditing by remember { mutableStateOf(false) }

    val isFront = circuit.panelSide.equals("Front Side", ignoreCase = true)
    val isDark = LocalIsDarkTheme.current
    val sideColor = if (isFront) {
        if (isDark) Color(0xFF38BDF8) else ColorFrontSide
    } else {
        if (isDark) Color(0xFFFBBF24) else ColorBackSide
    }
    val sideBg = if (isFront) {
        if (isDark) Color(0xFF38BDF8).copy(alpha = 0.2f) else ColorFrontSideContainer
    } else {
        if (isDark) Color(0xFFFBBF24).copy(alpha = 0.2f) else ColorBackSideContainer
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("circuit_detail_modal")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
                .verticalScroll(rememberScrollState())
        ) {
            // Header Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = if (isBengali) "মোটর সার্কিট বিবরণ" else "Motor Circuit Details",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = circuit.circuitId,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 1.sp
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier.testTag("modal_fav_button")
                    ) {
                        Icon(
                            imageVector = if (circuit.isFavorite) Icons.Default.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = "Bookmark",
                            tint = if (circuit.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                        )
                    }

                    IconButton(
                        onClick = {
                            val textToCopy = buildCircuitSummary(circuit, isBengali)
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("Motor Details", textToCopy))
                            Toast.makeText(context, if (isBengali) "সার্কিট বিবরণ কপি হয়েছে" else "Details copied", Toast.LENGTH_SHORT).show()
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = "Copy",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    IconButton(
                        onClick = {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Circuit ${circuit.circuitId} - ${circuit.panelNo}")
                                putExtra(Intent.EXTRA_TEXT, buildCircuitSummary(circuit, isBengali))
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Share Motor Details"))
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Share",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Visual Cabinet Location Card (Front / Back switchgear representation)
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = if (isBengali) "প্যানেল ক্যাবিনেট অবস্থান" else "Control Cabinet Position",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    val frontColor = if (isDark) Color(0xFF38BDF8) else ColorFrontSide
                    val frontBg = if (isDark) Color(0xFF38BDF8).copy(alpha = 0.18f) else ColorFrontSideContainer
                    val backColor = if (isDark) Color(0xFFFBBF24) else ColorBackSide
                    val backBg = if (isDark) Color(0xFFFBBF24).copy(alpha = 0.18f) else ColorBackSideContainer

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Front Side Cabinet Mockup
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(84.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isFront) frontBg else MaterialTheme.colorScheme.surface)
                                .border(
                                    width = if (isFront) 3.dp else 1.dp,
                                    color = if (isFront) frontColor else MaterialTheme.colorScheme.outlineVariant,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .padding(10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = if (isBengali) "সামনের দিক" else "FRONT SIDE",
                                    fontSize = 17.sp,
                                    lineHeight = 22.sp,
                                    fontWeight = if (isFront) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    color = if (isFront) frontColor else MaterialTheme.colorScheme.outline
                                )
                                if (isFront) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Surface(
                                        color = frontColor,
                                        shape = CircleShape,
                                        modifier = Modifier.size(10.dp)
                                    ) {}
                                }
                            }
                        }

                        // Back Side Cabinet Mockup
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(84.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (!isFront) backBg else MaterialTheme.colorScheme.surface)
                                .border(
                                    width = if (!isFront) 3.dp else 1.dp,
                                    color = if (!isFront) backColor else MaterialTheme.colorScheme.outlineVariant,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .padding(10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = if (isBengali) "পেছনের দিক" else "BACK SIDE",
                                    fontSize = 17.sp,
                                    lineHeight = 22.sp,
                                    fontWeight = if (!isFront) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    color = if (!isFront) backColor else MaterialTheme.colorScheme.outline
                                )
                                if (!isFront) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Surface(
                                        color = backColor,
                                        shape = CircleShape,
                                        modifier = Modifier.size(10.dp)
                                    ) {}
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.MeetingRoom,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${if (isBengali) "প্যানেল:" else "Panel:"} ${circuit.panelNo}",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Surface(
                            color = sideBg,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = if (isBengali) {
                                    if (isFront) "সামনের দিক (Front)" else "পেছনের দিক (Back)"
                                } else {
                                    circuit.panelSide
                                },
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = sideColor,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Technical Specifications List
            Text(
                text = if (isBengali) "টেকনিক্যাল স্পেসিফিকেশন" else "Technical Specifications",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(8.dp))

            DetailRow(
                icon = Icons.Default.ElectricMeter,
                label = if (isBengali) "মোটরের নাম ও বিবরণ" else "Motor Description",
                value = circuit.motorDescription.ifBlank { "—" }
            )

            DetailRow(
                icon = Icons.Default.Bolt,
                label = if (isBengali) "পাওয়ার রেটিং (KW / HP)" else "Power Rating",
                value = circuit.powerRating.ifBlank { "—" }
            )

            if (circuit.ratedCurrent.isNotBlank()) {
                DetailRow(
                    icon = Icons.Default.Speed,
                    label = if (isBengali) "রেটেড কারেন্ট (Rated Current)" else "Rated Current",
                    value = circuit.ratedCurrent
                )
            }

            if (circuit.voltage.isNotBlank()) {
                DetailRow(
                    icon = Icons.Default.ElectricMeter,
                    label = if (isBengali) "ভোল্টেজ (Voltage)" else "Voltage",
                    value = circuit.voltage
                )
            }

            if (circuit.rpm.isNotBlank()) {
                DetailRow(
                    icon = Icons.Default.Speed,
                    label = if (isBengali) "আর পি এম (RPM / Speed)" else "RPM / Speed",
                    value = circuit.rpm
                )
            }

            DetailRow(
                icon = Icons.Default.Bolt,
                label = if (isBengali) "স্টার্টার টাইপ (Starter Type)" else "Starter Type",
                value = getStarterFullDescription(circuit.starterType, isBengali)
            )

            DetailRow(
                icon = Icons.Default.LocationOn,
                label = if (isBengali) "লোকেশন / এরিয়া" else "Location / Area",
                value = circuit.locationArea.ifBlank { "—" }
            )

            DetailRow(
                icon = Icons.Default.ContentCopy,
                label = if (isBengali) "মন্তব্য / নোট" else "Remarks / Notes",
                value = circuit.remarks.ifBlank { "—" }
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Maintenance Notes Section
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isBengali) "রক্ষণাবেক্ষণ নোট (টেকনিশিয়ান)" else "Maintenance Notes (Technician)",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (!isNotesEditing && notesText.isNotBlank()) {
                            IconButton(onClick = { isNotesEditing = true }) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Edit notes",
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    if (isNotesEditing || notesText.isBlank()) {
                        OutlinedTextField(
                            value = notesText,
                            onValueChange = { notesText = it },
                            placeholder = {
                                Text(
                                    if (isBengali) "কারেন্ট লোড, ওভারলোড সেটিং, ট্রিপ হিস্ট্রি বা সার্ভিসিং নোট লিখুন..."
                                    else "Enter load current, overload setting, trip history or servicing notes..."
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("circuit_notes_input"),
                            minLines = 2,
                            maxLines = 4
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = {
                                    onSaveNotes(notesText)
                                    isNotesEditing = false
                                    Toast.makeText(
                                        context,
                                        if (isBengali) "নোট সংরক্ষণ করা হয়েছে" else "Notes saved",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                },
                                modifier = Modifier.testTag("save_notes_btn")
                            ) {
                                Icon(imageVector = Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isBengali) "সংরক্ষণ করুন" else "Save Notes")
                            }
                        }
                    } else {
                        Text(
                            text = notesText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Action Buttons (Edit, Delete)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("modal_edit_btn")
                ) {
                    Icon(imageVector = Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isBengali) "এডিট করুন" else "Edit Circuit")
                }

                Button(
                    onClick = onDelete,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("modal_delete_btn")
                ) {
                    Icon(imageVector = Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isBengali) "মুছুন" else "Delete")
                }
            }
        }
    }
}

@Composable
fun DetailRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .size(20.dp)
                .padding(top = 2.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

private fun getStarterFullDescription(starterType: String, isBengali: Boolean): String {
    return when (starterType.trim().lowercase()) {
        "vfd" -> if (isBengali) "VFD (Variable Frequency Drive / স্পিড কন্ট্রোল)" else "VFD (Variable Frequency Drive)"
        "star-delta" -> if (isBengali) "Star-Delta (স্টার-ডেল্টা স্টার্টার)" else "Star-Delta Starter"
        "dol" -> if (isBengali) "DOL (Direct On Line / সরাসরি সংযোগ)" else "DOL (Direct On Line)"
        "soft starter", "soft stater" -> if (isBengali) "Soft Starter (সফট স্টার্টার)" else "Soft Starter"
        "reverse/forward" -> if (isBengali) "Reverse/Forward (রিভার্স/ফরওয়ার্ড স্টার্টার)" else "Reverse/Forward Starter"
        else -> starterType.ifBlank { "—" }
    }
}

private fun buildCircuitSummary(circuit: MotorCircuit, isBengali: Boolean): String {
    return buildString {
        appendLine("⚡ PM-4 Motor Circuit Record")
        appendLine("Circuit ID: ${circuit.circuitId}")
        appendLine("Panel: ${circuit.panelNo} (${circuit.panelSide})")
        appendLine("Description: ${circuit.motorDescription}")
        if (circuit.powerRating.isNotBlank()) appendLine("Power: ${circuit.powerRating}")
        if (circuit.ratedCurrent.isNotBlank()) appendLine("Rated Current: ${circuit.ratedCurrent}")
        if (circuit.voltage.isNotBlank()) appendLine("Voltage: ${circuit.voltage}")
        if (circuit.rpm.isNotBlank()) appendLine("RPM: ${circuit.rpm}")
        if (circuit.starterType.isNotBlank()) appendLine("Starter: ${circuit.starterType}")
        if (circuit.locationArea.isNotBlank()) appendLine("Area: ${circuit.locationArea}")
        if (circuit.userNotes.isNotBlank()) appendLine("Notes: ${circuit.userNotes}")
    }
}

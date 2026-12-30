package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.MotorCircuit

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AddEditCircuitDialog(
    circuitToEdit: MotorCircuit?,
    isBengali: Boolean,
    onDismiss: () -> Unit,
    onSave: (MotorCircuit) -> Unit
) {
    val isEditing = circuitToEdit != null
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var circuitId by remember { mutableStateOf(circuitToEdit?.circuitId ?: "") }
    var panelNo by remember { mutableStateOf(circuitToEdit?.panelNo ?: "Panel-01") }
    var panelSide by remember { mutableStateOf(circuitToEdit?.panelSide ?: "Front Side") }
    var motorDescription by remember { mutableStateOf(circuitToEdit?.motorDescription ?: "") }

    // Electrical Specs
    var powerRating by remember { mutableStateOf(circuitToEdit?.powerRating ?: "") }
    var ratedCurrent by remember { mutableStateOf(circuitToEdit?.ratedCurrent ?: "") }
    var voltage by remember { mutableStateOf(circuitToEdit?.voltage ?: "") }
    var rpm by remember { mutableStateOf(circuitToEdit?.rpm ?: "") }
    var starterType by remember { mutableStateOf(circuitToEdit?.starterType ?: "DOL") }

    // Location & Notes
    var locationArea by remember { mutableStateOf(circuitToEdit?.locationArea ?: "") }
    var remarks by remember { mutableStateOf(circuitToEdit?.remarks ?: "") }

    var isError by remember { mutableStateOf(false) }

    val starterOptions = listOf("DOL", "Star-Delta", "VFD", "Soft Starter", "Reverse/Forward")
    val sideOptions = listOf("Front Side", "Back Side")

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("add_edit_bottom_sheet")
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
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isEditing) {
                        if (isBengali) "সার্কিট সম্পাদনা করুন" else "Edit Motor Circuit"
                    } else {
                        if (isBengali) "নতুন সার্কিট যুক্ত করুন" else "Add New Motor Circuit"
                    },
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                IconButton(onClick = onDismiss) {
                    Icon(imageVector = Icons.Default.Close, contentDescription = "Close")
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 1. Basic Info Section
            Text(
                text = if (isBengali) "১. সাধারণ তথ্য (Basic Info)" else "1. Basic Info",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(8.dp))

            // Circuit ID & Panel No side by side
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = circuitId,
                    onValueChange = {
                        circuitId = it
                        if (it.isNotBlank()) isError = false
                    },
                    label = { Text(if (isBengali) "সার্কিট আইডি *" else "Circuit ID *") },
                    placeholder = { Text("e.g. P362M") },
                    isError = isError && circuitId.isBlank(),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("input_circuit_id")
                )

                OutlinedTextField(
                    value = panelNo,
                    onValueChange = { panelNo = it },
                    label = { Text(if (isBengali) "প্যানেল নম্বর *" else "Panel No *") },
                    placeholder = { Text("e.g. Panel-01") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("input_panel_no")
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Panel Side Selection
            Text(
                text = if (isBengali) "প্যানেল সাইড" else "Panel Side",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                sideOptions.forEach { side ->
                    FilterChip(
                        selected = panelSide == side,
                        onClick = { panelSide = side },
                        label = {
                            Text(
                                if (isBengali) {
                                    if (side == "Front Side") "সামনের দিক (Front)" else "পেছনের দিক (Back)"
                                } else side
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Motor Description
            OutlinedTextField(
                value = motorDescription,
                onValueChange = { motorDescription = it },
                label = { Text(if (isBengali) "মোটরের নাম ও বিবরণ" else "Motor Description") },
                placeholder = { Text("e.g. Cloudy w.w. transfer pump") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_motor_desc")
            )

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(10.dp))

            // 2. Electrical Specifications Section
            Text(
                text = if (isBengali) "২. ইলেকট্রিক্যাল স্পেসিফিকেশন (Electrical Specs)" else "2. Electrical Specs",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(8.dp))

            // Power Rating & Rated Current side-by-side
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = powerRating,
                    onValueChange = { powerRating = it },
                    label = { Text(if (isBengali) "পাওয়ার রেটিং" else "Power Rating") },
                    placeholder = { Text("e.g. 7.5 KW / 10 HP") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("input_power_rating")
                )

                OutlinedTextField(
                    value = ratedCurrent,
                    onValueChange = { ratedCurrent = it },
                    label = { Text(if (isBengali) "রেটেড কারেন্ট" else "Rated Current") },
                    placeholder = { Text("e.g. 15 A") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("input_rated_current")
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Voltage & RPM side-by-side
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = voltage,
                    onValueChange = { voltage = it },
                    label = { Text(if (isBengali) "ভোল্টেজ" else "Voltage") },
                    placeholder = { Text("e.g. 400 V") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("input_voltage")
                )

                OutlinedTextField(
                    value = rpm,
                    onValueChange = { rpm = it },
                    label = { Text(if (isBengali) "আর পি এম" else "RPM / Speed") },
                    placeholder = { Text("e.g. 1480 RPM") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("input_rpm")
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Starter Type Selection
            Text(
                text = if (isBengali) "স্টার্টার টাইপ" else "Starter Type",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                starterOptions.forEach { type ->
                    FilterChip(
                        selected = starterType == type,
                        onClick = { starterType = type },
                        label = { Text(type) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(10.dp))

            // 3. Location & Remarks Section (VERY CLEAR AND PROMINENT)
            Text(
                text = if (isBengali) "৩. অবস্থান ও মন্তব্য (Location & Remarks)" else "3. Location & Remarks",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(8.dp))

            // লোকেশন / এরিয়া (Location / Area)
            OutlinedTextField(
                value = locationArea,
                onValueChange = { locationArea = it },
                label = { Text(if (isBengali) "লোকেশন / এরিয়া (Location / Area)" else "Location / Area") },
                placeholder = { Text("e.g. PM-3, Press Section, Finishing Refiner") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_location_area")
            )

            Spacer(modifier = Modifier.height(10.dp))

            // মন্তব্য / নোট (Remarks / Notes)
            OutlinedTextField(
                value = remarks,
                onValueChange = { remarks = it },
                label = { Text(if (isBengali) "মন্তব্য / নোট (Remarks / Notes)" else "Remarks / Notes") },
                placeholder = { Text("e.g. Regular inspection, bearing greased, breaker setting") },
                minLines = 2,
                maxLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_remarks")
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Action Buttons (বাতিল ও সংরক্ষণ করুন)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (isBengali) "বাতিল" else "Cancel")
                }

                Button(
                    onClick = {
                        if (circuitId.isBlank() || panelNo.isBlank()) {
                            isError = true
                            return@Button
                        }
                        val updated = circuitToEdit?.copy(
                            circuitId = circuitId.trim(),
                            panelNo = panelNo.trim(),
                            panelSide = panelSide,
                            motorDescription = motorDescription.trim(),
                            powerRating = powerRating.trim(),
                            ratedCurrent = ratedCurrent.trim(),
                            voltage = voltage.trim(),
                            rpm = rpm.trim(),
                            starterType = starterType,
                            locationArea = locationArea.trim(),
                            remarks = remarks.trim()
                        ) ?: MotorCircuit(
                            slNo = 999,
                            circuitId = circuitId.trim(),
                            panelNo = panelNo.trim(),
                            panelSide = panelSide,
                            motorDescription = motorDescription.trim(),
                            powerRating = powerRating.trim(),
                            ratedCurrent = ratedCurrent.trim(),
                            voltage = voltage.trim(),
                            rpm = rpm.trim(),
                            starterType = starterType,
                            locationArea = locationArea.trim(),
                            remarks = remarks.trim()
                        )
                        onSave(updated)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dialog_save_btn")
                ) {
                    Icon(imageVector = Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isBengali) "সংরক্ষণ করুন" else "Save")
                }
            }
        }
    }
}

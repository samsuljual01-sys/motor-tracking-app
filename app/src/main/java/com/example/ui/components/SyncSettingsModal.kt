package com.example.ui.components

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.sync.SyncStatusState
import com.example.ui.theme.ColorBackSide
import com.example.ui.theme.ColorStarDelta
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SyncSettingsModal(
    syncState: SyncStatusState,
    totalCircuits: Int,
    isBengali: Boolean,
    onDismiss: () -> Unit,
    onSyncNow: () -> Unit,
    onSaveUrl: (String) -> Boolean,
    onBuildJsonExport: suspend () -> String,
    onBuildCsvExport: suspend () -> String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var urlInput by remember(syncState.remoteUrl) { mutableStateOf(syncState.remoteUrl) }
    var urlError by remember { mutableStateOf(false) }

    val jsonSaveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val content = onBuildJsonExport()
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.write(content.toByteArray(Charsets.UTF_8))
                        }
                    }
                    Toast.makeText(
                        context,
                        if (isBengali) "motors.json সফলভাবে সংরক্ষিত হয়েছে" else "motors.json saved",
                        Toast.LENGTH_SHORT
                    ).show()
                } catch (_: Exception) {
                    Toast.makeText(
                        context,
                        if (isBengali) "ফাইল সংরক্ষণ করা যায়নি" else "Failed to save file",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    val csvSaveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val content = onBuildCsvExport()
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.write(content.toByteArray(Charsets.UTF_8))
                        }
                    }
                    Toast.makeText(
                        context,
                        if (isBengali) "motors.csv সফলভাবে সংরক্ষিত হয়েছে" else "motors.csv saved",
                        Toast.LENGTH_SHORT
                    ).show()
                } catch (_: Exception) {
                    Toast.makeText(
                        context,
                        if (isBengali) "ফাইল সংরক্ষণ করা যায়নি" else "Failed to save file",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    val lastSyncLabel = remember(syncState.lastSyncTimeMillis, isBengali) {
        if (syncState.lastSyncTimeMillis <= 0L) {
            if (isBengali) "এখনো সিঙ্ক হয়নি" else "Never synced yet"
        } else {
            val fmt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
            fmt.format(Date(syncState.lastSyncTimeMillis))
        }
    }

    val statusTint = when (syncState.statusCode) {
        "updated", "up_to_date" -> ColorStarDelta
        "offline", "no_url" -> ColorBackSide
        "error" -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.primary
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("sync_settings_modal")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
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
                            imageVector = Icons.Default.CloudSync,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = if (isBengali) "অটো-আপডেট ও অফলাইন সিঙ্ক" else "Auto-Update & Offline Sync",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isBengali) "লগইন ছাড়াই সবার ফোনে অটো আপডেট" else "No login needed — offline-first",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_sync_modal_btn")
                ) {
                    Icon(imageVector = Icons.Default.Close, contentDescription = "Close")
                }
            }

            // Status Card
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (syncState.isSyncing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = when (syncState.statusCode) {
                                    "updated", "up_to_date" -> Icons.Default.CheckCircle
                                    "offline" -> Icons.Default.CloudOff
                                    "error" -> Icons.Default.ErrorOutline
                                    else -> Icons.Default.CloudDone
                                },
                                contentDescription = null,
                                tint = statusTint,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Text(
                            text = when {
                                isBengali && syncState.messageBn.isNotBlank() -> syncState.messageBn
                                !isBengali && syncState.messageEn.isNotBlank() -> syncState.messageEn
                                syncState.remoteUrl.isBlank() ->
                                    if (isBengali) "অ্যাপটি সম্পূর্ণ অফলাইনে সংরক্ষিত ডেটা দিয়ে চলছে।"
                                    else "Running fully offline with saved data."
                                syncState.isOnline ->
                                    if (isBengali) "ইন্টারনেট সংযুক্ত — অটো-সিঙ্ক চালু।"
                                    else "Online — auto-sync is active."
                                else ->
                                    if (isBengali) "ইন্টারনেট নেই — মোবাইলের সংরক্ষিত ডেটা চলছে।"
                                    else "Offline — showing saved phone data."
                            },
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (isBengali) "মোট সার্কিট: $totalCircuits টি" else "Total circuits: $totalCircuits",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (isBengali) "শেষ সিঙ্ক: $lastSyncLabel" else "Last sync: $lastSyncLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Remote HTTPS Feed URL
            Text(
                text = if (isBengali) "অটো-আপডেট ডেটা লিঙ্ক (JSON / CSV)" else "Auto-Update Data URL (JSON / CSV)",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )

            OutlinedTextField(
                value = urlInput,
                onValueChange = {
                    urlInput = it
                    urlError = false
                },
                placeholder = {
                    Text("https://raw.githubusercontent.com/.../motors.json")
                },
                supportingText = {
                    Text(
                        if (urlError) {
                            if (isBengali) "অনুগ্রহ করে সঠিক https:// লিঙ্ক দিন" else "Please enter a valid https:// URL"
                        } else {
                            if (isBengali) "GitHub Raw লিঙ্ক অথবা Google Sheets CSV লিঙ্ক দিলে ইন্টারনেট পেলেই ডেটা অটো আপডেট হবে।"
                            else "Paste a GitHub Raw JSON/CSV link or Google Sheets link for automatic updates."
                        }
                    )
                },
                isError = urlError,
                singleLine = false,
                maxLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sync_url_input")
            )

            // Save & Sync Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val saved = onSaveUrl(urlInput)
                        if (!saved) {
                            urlError = true
                        } else {
                            Toast.makeText(
                                context,
                                if (isBengali) "লিঙ্ক সংরক্ষিত হয়েছে ও সিঙ্ক হচ্ছে" else "Link saved — syncing",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("save_sync_url_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Save,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isBengali) "লিঙ্ক সেভ" else "Save Link")
                }

                Button(
                    onClick = onSyncNow,
                    enabled = !syncState.isSyncing,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("sync_now_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Sync,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isBengali) "এখনই সিঙ্ক" else "Sync Now")
                }
            }

            HorizontalDivider()

            // Export Section for Admin
            Text(
                text = if (isBengali) "অ্যাডমিনের জন্য ডেটা এক্সপোর্ট" else "Export Master Data (For Admin)",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { jsonSaveLauncher.launch("motors.json") },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("export_json_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Download,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("motors.json")
                }

                OutlinedButton(
                    onClick = { csvSaveLauncher.launch("motors.csv") },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("export_csv_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Download,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("motors.csv")
                }
            }

            // Safety & Setup Guide Card
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isBengali) {
                            "১. উপরের বাটনে ক্লিক করে motors.json অথবা motors.csv ফাইলটি নামান।\n" +
                                "২. ফাইলটি GitHub-এ আপলোড করে Raw লিঙ্ক নিন অথবা Google Sheets-এ আপলোড করে Publish to Web (CSV) লিঙ্ক নিন।\n" +
                                "৩. লিঙ্কটি সবার APK-তে সেট করে দিলে আপনি যখনই GitHub বা Sheet পরিবর্তন করবেন, ইন্টারনেট পেলেই সবার ফোনে তথ্য অটো আপডেট হবে—ব্যবহারকারীদের নিজস্ব নোট ও বুকমার্ক কখনো মুছবে না।"
                        } else {
                            "1. Export motors.json or motors.csv above.\n" +
                                "2. Upload it to GitHub (copy Raw URL) or Google Sheets (Publish to Web as CSV).\n" +
                                "3. Once set, every phone updates automatically when online while keeping each user's notes and bookmarks safe."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }
    }
}

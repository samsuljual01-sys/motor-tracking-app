package com.example.data.sync

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

sealed class SyncResult {
    data class Updated(val updatedCount: Int, val addedCount: Int, val totalRemote: Int) : SyncResult()
    data class UpToDate(val totalRemote: Int) : SyncResult()
    data object NoUrlConfigured : SyncResult()
    data object Offline : SyncResult()
    data class Error(val messageEn: String, val messageBn: String) : SyncResult()
}

data class SyncStatusState(
    val remoteUrl: String = "",
    val isOnline: Boolean = false,
    val isSyncing: Boolean = false,
    val lastSyncTimeMillis: Long = 0L,
    val lastSyncCount: Int = 0,
    val statusCode: String = "idle", // idle, syncing, updated, up_to_date, offline, no_url, error
    val messageEn: String = "",
    val messageBn: String = ""
)

class CircuitSyncManager(private val context: Context) {

    private val prefs = context.getSharedPreferences(CircuitSyncConfig.PREFS_NAME, Context.MODE_PRIVATE)
    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val _syncState = MutableStateFlow(
        SyncStatusState(
            remoteUrl = getRemoteUrl(),
            isOnline = checkIsOnline(),
            lastSyncTimeMillis = prefs.getLong(CircuitSyncConfig.KEY_LAST_SYNC_TIME, 0L),
            lastSyncCount = prefs.getInt(CircuitSyncConfig.KEY_LAST_SYNC_COUNT, 0),
            statusCode = if (getRemoteUrl().isBlank()) "no_url" else if (checkIsOnline()) "idle" else "offline"
        )
    )
    val syncState: StateFlow<SyncStatusState> = _syncState.asStateFlow()

    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    fun getRemoteUrl(): String {
        val saved = prefs.getString(CircuitSyncConfig.KEY_REMOTE_URL, "")?.trim().orEmpty()
        return saved.ifEmpty { CircuitSyncConfig.DEFAULT_REMOTE_DATA_URL }
    }

    /**
     * Validates and saves a new HTTPS feed URL (GitHub raw or Google Sheets CSV).
     * Clears cached ETag/hash so the next sync fetches the fresh feed immediately.
     */
    fun saveRemoteUrl(rawInput: String): String? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            prefs.edit()
                .remove(CircuitSyncConfig.KEY_REMOTE_URL)
                .remove(CircuitSyncConfig.KEY_LAST_ETAG)
                .remove(CircuitSyncConfig.KEY_LAST_CONTENT_HASH)
                .apply()
            val fallback = CircuitSyncConfig.DEFAULT_REMOTE_DATA_URL
            _syncState.value = _syncState.value.copy(
                remoteUrl = fallback,
                statusCode = if (fallback.isBlank()) "no_url" else "idle",
                messageEn = "",
                messageBn = ""
            )
            return fallback
        }

        val normalized = CircuitSyncConfig.normalizeAndValidateUrl(trimmed) ?: return null
        prefs.edit()
            .putString(CircuitSyncConfig.KEY_REMOTE_URL, normalized)
            .remove(CircuitSyncConfig.KEY_LAST_ETAG)
            .remove(CircuitSyncConfig.KEY_LAST_CONTENT_HASH)
            .apply()
        _syncState.value = _syncState.value.copy(
            remoteUrl = normalized,
            statusCode = "idle",
            messageEn = "",
            messageBn = ""
        )
        return normalized
    }

    fun checkIsOnline(): Boolean {
        val activeNetwork = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(activeNetwork) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    /**
     * Registers a lightweight network listener so that whenever a device
     * moves from offline (control room) back into Wi-Fi/mobile coverage,
     * the latest motor circuit catalog is downloaded automatically.
     */
    fun registerAutoSyncCallback(onReconnect: () -> Unit) {
        if (networkCallback != null) return
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                _syncState.value = _syncState.value.copy(isOnline = true)
                onReconnect()
            }

            override fun onLost(network: Network) {
                _syncState.value = _syncState.value.copy(isOnline = checkIsOnline())
            }
        }
        networkCallback = callback
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        try {
            connectivityManager.registerNetworkCallback(request, callback)
        } catch (_: Exception) {
            networkCallback = null
        }
    }

    fun unregisterAutoSyncCallback() {
        networkCallback?.let { cb ->
            try {
                connectivityManager.unregisterNetworkCallback(cb)
            } catch (_: Exception) {
            }
        }
        networkCallback = null
    }

    /**
     * Downloads the latest JSON or CSV feed from the configured public HTTPS URL.
     * Uses ETag & SHA-256 hash so unchanged data uses virtually no mobile data.
     */
    suspend fun fetchAndMerge(
        force: Boolean = false,
        mergeAction: suspend (List<com.example.data.model.MotorCircuit>) -> Pair<Int, Int>
    ): SyncResult {
        val url = getRemoteUrl()
        if (url.isBlank()) {
            _syncState.value = _syncState.value.copy(
                remoteUrl = "",
                isSyncing = false,
                isOnline = checkIsOnline(),
                statusCode = "no_url",
                messageEn = "No sync link set yet. App works fully offline.",
                messageBn = "সিঙ্ক লিঙ্ক এখনো সেট করা হয়নি। অ্যাপ সম্পূর্ণ অফলাইনে চলছে।"
            )
            return SyncResult.NoUrlConfigured
        }

        if (!checkIsOnline()) {
            _syncState.value = _syncState.value.copy(
                isSyncing = false,
                isOnline = false,
                statusCode = "offline",
                messageEn = "Offline — using saved phone data.",
                messageBn = "ইন্টারনেট নেই — মোবাইলের সংরক্ষিত ডেটা দেখানো হচ্ছে।"
            )
            return SyncResult.Offline
        }

        if (_syncState.value.isSyncing) {
            return SyncResult.UpToDate(_syncState.value.lastSyncCount)
        }

        _syncState.value = _syncState.value.copy(
            isSyncing = true,
            isOnline = true,
            statusCode = "syncing",
            messageEn = "Checking for updates...",
            messageBn = "নতুন আপডেট খোঁজা হচ্ছে..."
        )

        return withContext(Dispatchers.IO) {
            try {
                val requestBuilder = Request.Builder()
                    .url(url)
                    .header("User-Agent", "PM4-MotorCircuitTracker/1.0")

                if (!force) {
                    val savedEtag = prefs.getString(CircuitSyncConfig.KEY_LAST_ETAG, null)
                    if (!savedEtag.isNullOrBlank()) {
                        requestBuilder.header("If-None-Match", savedEtag)
                    }
                }

                httpClient.newCall(requestBuilder.build()).execute().use { response ->
                    val now = System.currentTimeMillis()
                    if (response.code == 304) {
                        prefs.edit().putLong(CircuitSyncConfig.KEY_LAST_SYNC_TIME, now).apply()
                        _syncState.value = _syncState.value.copy(
                            isSyncing = false,
                            lastSyncTimeMillis = now,
                            statusCode = "up_to_date",
                            messageEn = "Already up to date.",
                            messageBn = "সব তথ্য ইতিমধ্যেই আপডেট আছে।"
                        )
                        return@withContext SyncResult.UpToDate(_syncState.value.lastSyncCount)
                    }

                    if (!response.isSuccessful) {
                        val msgEn = "Server returned HTTP ${response.code}."
                        val msgBn = "সার্ভার থেকে ত্রুটি পাওয়া গেছে (HTTP ${response.code})।"
                        _syncState.value = _syncState.value.copy(
                            isSyncing = false,
                            statusCode = "error",
                            messageEn = msgEn,
                            messageBn = msgBn
                        )
                        return@withContext SyncResult.Error(msgEn, msgBn)
                    }

                    val bodyText = response.body?.string().orEmpty()
                    val newHash = sha256(bodyText)
                    val oldHash = prefs.getString(CircuitSyncConfig.KEY_LAST_CONTENT_HASH, null)
                    val newEtag = response.header("ETag")

                    if (!force && newHash == oldHash && oldHash != null) {
                        prefs.edit()
                            .putLong(CircuitSyncConfig.KEY_LAST_SYNC_TIME, now)
                            .apply { if (!newEtag.isNullOrBlank()) putString(CircuitSyncConfig.KEY_LAST_ETAG, newEtag) }
                            .apply()
                        _syncState.value = _syncState.value.copy(
                            isSyncing = false,
                            lastSyncTimeMillis = now,
                            statusCode = "up_to_date",
                            messageEn = "Already up to date.",
                            messageBn = "সব তথ্য ইতিমধ্যেই আপডেট আছে।"
                        )
                        return@withContext SyncResult.UpToDate(_syncState.value.lastSyncCount)
                    }

                    val parsedCircuits = CircuitSyncParser.parse(bodyText)
                    if (parsedCircuits.isEmpty()) {
                        val msgEn = "No valid motor circuits found in that link."
                        val msgBn = "এই লিঙ্কে কোনো সঠিক মোটর সার্কিটের তথ্য পাওয়া যায়নি।"
                        _syncState.value = _syncState.value.copy(
                            isSyncing = false,
                            statusCode = "error",
                            messageEn = msgEn,
                            messageBn = msgBn
                        )
                        return@withContext SyncResult.Error(msgEn, msgBn)
                    }

                    val (updatedCount, addedCount) = mergeAction(parsedCircuits)

                    prefs.edit()
                        .putLong(CircuitSyncConfig.KEY_LAST_SYNC_TIME, now)
                        .putString(CircuitSyncConfig.KEY_LAST_CONTENT_HASH, newHash)
                        .putInt(CircuitSyncConfig.KEY_LAST_SYNC_COUNT, parsedCircuits.size)
                        .apply { if (!newEtag.isNullOrBlank()) putString(CircuitSyncConfig.KEY_LAST_ETAG, newEtag) }
                        .apply()

                    val msgEn = "Synced! $updatedCount updated, $addedCount new."
                    val msgBn = "আপডেট সম্পন্ন! ${updatedCount}টি পরিবর্তিত, ${addedCount}টি নতুন যুক্ত।"
                    _syncState.value = _syncState.value.copy(
                        isSyncing = false,
                        lastSyncTimeMillis = now,
                        lastSyncCount = parsedCircuits.size,
                        statusCode = "updated",
                        messageEn = msgEn,
                        messageBn = msgBn
                    )
                    SyncResult.Updated(updatedCount, addedCount, parsedCircuits.size)
                }
            } catch (e: Exception) {
                val msgEn = "Sync failed: ${e.localizedMessage ?: "Connection error"}"
                val msgBn = "আপডেট ব্যর্থ হয়েছে। লিঙ্ক ও ইন্টারনেট সংযোগ পরীক্ষা করুন।"
                _syncState.value = _syncState.value.copy(
                    isSyncing = false,
                    statusCode = "error",
                    messageEn = msgEn,
                    messageBn = msgBn
                )
                SyncResult.Error(msgEn, msgBn)
            }
        }
    }

    private fun sha256(text: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}

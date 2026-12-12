package com.example.data

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

sealed class DocumentSyncResult {
    data class Success(val locationLabel: String, val syncedAtMillis: Long) : DocumentSyncResult()
    data class Failure(val reason: String) : DocumentSyncResult()
}

data class LatestLedgerFile(
    val content: String,
    val displayName: String,
    val lastModifiedMillis: Long,
    val locationLabel: String,
    val contentHash: Long
)

/**
 * Continuously synchronizes the entire readable ledger to a SINGLE text file
 * (`Documents/NotluHesap_Gecmis.txt`) AND automatically discovers/reads the most recent
 * ledger `.txt` file in `Documents/` with ZERO storage permissions.
 *
 * - On Android 10+ (API 29+): Uses Scoped Storage `MediaStore.Files` owned by the app
 *   (`RELATIVE_PATH = Documents`) and overwrites the exact same URI in place (`"wt"`),
 *   never requiring `READ_EXTERNAL_STORAGE` / `WRITE_EXTERNAL_STORAGE` and never creating duplicates.
 * - On Android 7–9 (API 24–28): Falls back to zero-permission app-scoped external Documents
 *   directory (`getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS)/NotluHesap_Gecmis.txt`).
 */
class DocumentsSyncManager(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val writeMutex = Mutex()

    fun getLastKnownSyncedHash(): Long = prefs.getLong(KEY_LAST_SYNCED_HASH, 0L)

    fun getLastImportedHash(): Long = prefs.getLong(KEY_LAST_IMPORTED_HASH, 0L)

    fun markImportedHash(hash: Long) {
        prefs.edit().putLong(KEY_LAST_IMPORTED_HASH, hash).apply()
    }

    fun rememberSafBackupUri(uri: Uri) {
        prefs.edit().putString(KEY_SAF_BACKUP_URI, uri.toString()).apply()
    }

    /**
     * Checks whether a live, non-trashed, non-empty `NotluHesap_Gecmis*.txt` file currently exists
     * in the designated `Documents/` folder. Used on app launch & resume to detect when the user
     * deleted the external file so the app can immediately recreate it from in-app Room data.
     */
    suspend fun hasLiveDocumentsLedgerFile(): Boolean = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val savedUriString = prefs.getString(KEY_SYNC_URI, null)
                    if (!savedUriString.isNullOrBlank()) {
                        val savedUri = runCatching { Uri.parse(savedUriString) }.getOrNull()
                        if (savedUri != null && isUriAliveInDocuments(savedUri, requireNonEmpty = true)) {
                            return@runCatching true
                        } else {
                            prefs.edit().remove(KEY_SYNC_URI).apply()
                        }
                    }
                    val existingUri = findExistingOwnedMediaStoreUri(requireNonEmpty = true)
                    if (existingUri != null) {
                        prefs.edit().putString(KEY_SYNC_URI, existingUri.toString()).apply()
                        return@runCatching true
                    }
                    // Also check readable public Documents directly when OEM exposes it
                    val hasPublicFile = runCatching {
                        @Suppress("DEPRECATION")
                        val publicDocsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)
                        publicDocsDir != null && publicDocsDir.isDirectory && (
                            (publicDocsDir.canRead() &&
                                publicDocsDir.listFiles()?.any { it.isFile && it.length() > 0L && isLedgerFileName(it.name) } == true) ||
                                KNOWN_SYNC_FILE_NAMES.any { name ->
                                    val f = File(publicDocsDir, name)
                                    f.isFile && f.canRead() && f.length() > 0L
                                }
                            )
                    }.getOrDefault(false)
                    hasPublicFile
                } else {
                    val dir = appContext.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS) ?: appContext.filesDir
                    val file = File(dir, SYNC_FILE_NAME)
                    file.isFile && file.length() > 0L
                }
            }.getOrDefault(false)
        }
    }

    /**
     * Automatically locates and reads the most recently modified `NotluHesap_Gecmis*.txt` file
     * inside the designated `Documents/` location (MediaStore on API 29+, app-scoped Documents,
     * and public Documents when readable) without requesting any storage permissions.
     */
    suspend fun readLatestLedgerText(): LatestLedgerFile? = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            runCatching {
                val candidates = mutableListOf<FileCandidate>()

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    collectMediaStoreFileCandidatesQ(candidates)
                }

                // Persisted SAF document URI (when user previously picked a backup via SAF)
                val savedSafUriString = prefs.getString(KEY_SAF_BACKUP_URI, null)
                if (!savedSafUriString.isNullOrBlank()) {
                    val safUri = runCatching { Uri.parse(savedSafUriString) }.getOrNull()
                    if (safUri != null) {
                        val modMillis = queryUriModifiedMillis(safUri)
                        candidates.add(
                            FileCandidate(
                                displayName = SYNC_FILE_NAME,
                                lastModifiedMillis = modMillis,
                                locationLabel = PUBLIC_LOCATION_LABEL,
                                mediaStoreUri = null,
                                read = { readTextFromUri(safUri) }
                            )
                        )
                    }
                }

                // App-scoped Documents directory (always zero-permission across all API levels)
                val appDocsDir = appContext.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS)
                if (appDocsDir != null && appDocsDir.isDirectory) {
                    collectDirectoryCandidates(appDocsDir, candidates)
                }

                // Legacy filesDir fallback
                collectDirectoryCandidates(appContext.filesDir, candidates)

                // Public Documents & Downloads direct-path fallback (probes known filenames even if OEM blocks listFiles())
                runCatching {
                    @Suppress("DEPRECATION")
                    val publicDocsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)
                    if (publicDocsDir != null && publicDocsDir.isDirectory) {
                        collectDirectoryCandidates(publicDocsDir, candidates, probeKnownNames = true)
                    }
                }
                runCatching {
                    @Suppress("DEPRECATION")
                    val publicDownloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                    if (publicDownloadsDir != null && publicDownloadsDir.isDirectory) {
                        collectDirectoryCandidates(publicDownloadsDir, candidates, probeKnownNames = true)
                    }
                }

                // Try newest candidate first until one yields readable, genuinely importable ledger/JSON content
                val ordered = candidates.sortedByDescending { it.lastModifiedMillis }
                for (cand in ordered) {
                    val text = runCatching { cand.read() }.getOrNull()
                    if (!text.isNullOrBlank() && hasImportableContent(text)) {
                        // Cache discovered primary MediaStore URI so post-Clear-Data sync reuses it in place
                        if (cand.mediaStoreUri != null &&
                            cand.locationLabel.startsWith("Documents/", ignoreCase = true) &&
                            isPrimaryOrIndexedSyncFileName(cand.displayName)
                        ) {
                            if (prefs.getString(KEY_SYNC_URI, null).isNullOrBlank()) {
                                prefs.edit().putString(KEY_SYNC_URI, cand.mediaStoreUri.toString()).apply()
                            }
                        }
                        return@runCatching LatestLedgerFile(
                            content = text,
                            displayName = cand.displayName,
                            lastModifiedMillis = cand.lastModifiedMillis,
                            locationLabel = cand.locationLabel,
                            contentHash = computeContentHash(text)
                        )
                    }
                }
                null
            }.getOrNull()
        }
    }

    suspend fun syncLedgerText(textContent: String): DocumentSyncResult = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            runCatching {
                val res = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    syncViaMediaStoreQ(textContent)
                } else {
                    syncViaAppScopedDocumentsLegacy(textContent)
                }
                if (res is DocumentSyncResult.Success) {
                    prefs.edit().putLong(KEY_LAST_SYNCED_HASH, computeContentHash(textContent)).apply()
                }
                res
            }.getOrElse { err ->
                val fallback = if (com.example.util.AppLocale.isTurkish(appContext)) {
                    "Senkronizasyon hatası"
                } else {
                    "Sync error"
                }
                DocumentSyncResult.Failure(err.message ?: fallback)
            }
        }
    }

    private data class FileCandidate(
        val displayName: String,
        val lastModifiedMillis: Long,
        val locationLabel: String,
        val mediaStoreUri: Uri? = null,
        val read: () -> String?
    )

    private fun collectDirectoryCandidates(
        dir: File,
        out: MutableList<FileCandidate>,
        probeKnownNames: Boolean = false
    ) {
        val seenPaths = HashSet<String>()
        val files = runCatching { if (dir.canRead()) dir.listFiles() else null }.getOrNull()
        if (files != null) {
            for (file in files) {
                if (file.isFile && file.canRead() && file.length() > 0L && isLedgerFileName(file.name)) {
                    val pathKey = file.absolutePath
                    if (seenPaths.add(pathKey)) {
                        val targetFile = file
                        out.add(
                            FileCandidate(
                                displayName = targetFile.name,
                                lastModifiedMillis = targetFile.lastModified(),
                                locationLabel = "${dir.name}/${targetFile.name}",
                                read = { targetFile.readText(Charsets.UTF_8) }
                            )
                        )
                    }
                }
            }
        }
        if (probeKnownNames) {
            for (name in KNOWN_SYNC_FILE_NAMES) {
                val targetFile = File(dir, name)
                val pathKey = targetFile.absolutePath
                if (seenPaths.add(pathKey) && targetFile.isFile && targetFile.canRead() && targetFile.length() > 0L) {
                    out.add(
                        FileCandidate(
                            displayName = targetFile.name,
                            lastModifiedMillis = targetFile.lastModified(),
                            locationLabel = "${dir.name}/${targetFile.name}",
                            read = { targetFile.readText(Charsets.UTF_8) }
                        )
                    )
                }
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun collectMediaStoreFileCandidatesQ(out: MutableList<FileCandidate>) {
        val resolver = appContext.contentResolver
        val filesCollection = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.DATE_MODIFIED,
            MediaStore.MediaColumns.RELATIVE_PATH
        )
        val notTrashedClause = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            " AND ${MediaStore.MediaColumns.IS_TRASHED} = 0"
        } else {
            ""
        }
        val selection = "(${MediaStore.MediaColumns.DISPLAY_NAME} = ? OR ${MediaStore.MediaColumns.DISPLAY_NAME} LIKE ?) AND " +
            "(${MediaStore.MediaColumns.RELATIVE_PATH} = ? OR ${MediaStore.MediaColumns.RELATIVE_PATH} = ? OR " +
            "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ? OR ${MediaStore.MediaColumns.RELATIVE_PATH} = ? OR " +
            "${MediaStore.MediaColumns.RELATIVE_PATH} = ? OR ${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?)" +
            notTrashedClause
        val selectionArgs = arrayOf(
            SYNC_FILE_NAME,
            "$SYNC_FILE_PREFIX%.txt",
            "${Environment.DIRECTORY_DOCUMENTS}/",
            Environment.DIRECTORY_DOCUMENTS,
            "${Environment.DIRECTORY_DOCUMENTS}/%",
            "${Environment.DIRECTORY_DOWNLOADS}/",
            Environment.DIRECTORY_DOWNLOADS,
            "${Environment.DIRECTORY_DOWNLOADS}/%"
        )
        val seenUris = HashSet<String>()
        runCatching {
            resolver.query(
                filesCollection,
                projection,
                selection,
                selectionArgs,
                "${MediaStore.MediaColumns.DATE_MODIFIED} DESC, ${MediaStore.MediaColumns._ID} DESC"
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(0)
                    val name = cursor.getString(1) ?: SYNC_FILE_NAME
                    val modSec = cursor.getLong(2)
                    val relPath = cursor.getString(3).orEmpty().trimEnd('/')
                    val folderLabel = if (relPath.isNotBlank()) relPath else Environment.DIRECTORY_DOCUMENTS
                    val uri = ContentUris.withAppendedId(filesCollection, id)
                    seenUris.add(uri.toString())
                    out.add(
                        FileCandidate(
                            displayName = name,
                            lastModifiedMillis = modSec * 1000L,
                            locationLabel = "$folderLabel/$name",
                            mediaStoreUri = uri,
                            read = { readTextFromUri(uri) }
                        )
                    )
                }
            }
        }
        // Secondary MediaStore.Downloads probe in case user moved/exported their ledger into Downloads/
        val downloadsCollection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL)
        runCatching {
            resolver.query(
                downloadsCollection,
                arrayOf(
                    MediaStore.MediaColumns._ID,
                    MediaStore.MediaColumns.DISPLAY_NAME,
                    MediaStore.MediaColumns.DATE_MODIFIED
                ),
                "(${MediaStore.MediaColumns.DISPLAY_NAME} = ? OR ${MediaStore.MediaColumns.DISPLAY_NAME} LIKE ?)$notTrashedClause",
                arrayOf(SYNC_FILE_NAME, "$SYNC_FILE_PREFIX%.txt"),
                "${MediaStore.MediaColumns.DATE_MODIFIED} DESC, ${MediaStore.MediaColumns._ID} DESC"
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(0)
                    val name = cursor.getString(1) ?: SYNC_FILE_NAME
                    val modSec = cursor.getLong(2)
                    val uri = ContentUris.withAppendedId(downloadsCollection, id)
                    if (seenUris.add(uri.toString())) {
                        out.add(
                            FileCandidate(
                                displayName = name,
                                lastModifiedMillis = modSec * 1000L,
                                locationLabel = "${Environment.DIRECTORY_DOWNLOADS}/$name",
                                mediaStoreUri = null,
                                read = { readTextFromUri(uri) }
                            )
                        )
                    }
                }
            }
        }
        // Also check persisted sync URI only if it is still alive (not deleted or trashed) in Documents/
        val savedUriString = prefs.getString(KEY_SYNC_URI, null)
        if (!savedUriString.isNullOrBlank() && savedUriString !in seenUris) {
            val savedUri = runCatching { Uri.parse(savedUriString) }.getOrNull()
            if (savedUri != null && isUriAliveInDocuments(savedUri, requireNonEmpty = true)) {
                val modMillis = queryUriModifiedMillis(savedUri)
                out.add(
                    FileCandidate(
                        displayName = SYNC_FILE_NAME,
                        lastModifiedMillis = modMillis,
                        locationLabel = PUBLIC_LOCATION_LABEL,
                        mediaStoreUri = savedUri,
                        read = { readTextFromUri(savedUri) }
                    )
                )
            } else {
                prefs.edit().remove(KEY_SYNC_URI).apply()
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun isUriAliveInDocuments(uri: Uri, requireNonEmpty: Boolean): Boolean {
        return runCatching {
            val projection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                arrayOf(
                    MediaStore.MediaColumns.DISPLAY_NAME,
                    MediaStore.MediaColumns.RELATIVE_PATH,
                    MediaStore.MediaColumns.SIZE,
                    MediaStore.MediaColumns.IS_TRASHED
                )
            } else {
                arrayOf(
                    MediaStore.MediaColumns.DISPLAY_NAME,
                    MediaStore.MediaColumns.RELATIVE_PATH,
                    MediaStore.MediaColumns.SIZE
                )
            }
            appContext.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                if (!cursor.moveToFirst()) return@use false
                val name = cursor.getString(0).orEmpty()
                val relPath = cursor.getString(1).orEmpty()
                val size = cursor.getLong(2)
                val isTrashed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    cursor.getInt(3) != 0
                } else {
                    false
                }
                if (isTrashed) return@use false
                if (!isLedgerFileName(name)) return@use false
                if (!relPath.startsWith(Environment.DIRECTORY_DOCUMENTS, ignoreCase = true)) return@use false
                if (requireNonEmpty && size <= 0L) {
                    // Fallback check in case SIZE metadata lagged behind flush
                    val hasBytes = appContext.contentResolver.openInputStream(uri)?.use { it.read() != -1 } ?: false
                    if (!hasBytes) return@use false
                }
                true
            } ?: false
        }.getOrDefault(false)
    }

    private fun queryUriModifiedMillis(uri: Uri): Long {
        return runCatching {
            appContext.contentResolver.query(
                uri,
                arrayOf(MediaStore.MediaColumns.DATE_MODIFIED),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getLong(0) * 1000L else 0L
            } ?: 0L
        }.getOrDefault(0L)
    }

    private fun readTextFromUri(uri: Uri): String? {
        return runCatching {
            appContext.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                it.readText()
            }
        }.getOrNull()
    }

    private fun isLedgerFileName(name: String): Boolean {
        return name.equals(SYNC_FILE_NAME, ignoreCase = true) ||
            (name.startsWith(SYNC_FILE_PREFIX, ignoreCase = true) && name.endsWith(".txt", ignoreCase = true))
    }

    private fun isPrimaryOrIndexedSyncFileName(name: String): Boolean {
        return name.equals(SYNC_FILE_NAME, ignoreCase = true) ||
            (name.startsWith("$SYNC_FILE_PREFIX (", ignoreCase = true) && name.endsWith(").txt", ignoreCase = true))
    }

    private fun hasImportableContent(rawText: String): Boolean {
        return runCatching {
            if (HistoryTextCodec.isJsonBackup(rawText)) {
                BackupJsonCodec.decodeBackup(rawText).isNotEmpty()
            } else {
                val decoded = HistoryTextCodec.decodeLedgerText(rawText)
                decoded.entries.isNotEmpty() ||
                    decoded.archivedLabels.isNotEmpty() ||
                    decoded.groups.isNotEmpty() ||
                    decoded.categoryOverrides.isNotEmpty()
            }
        }.getOrDefault(false)
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun syncViaMediaStoreQ(textContent: String): DocumentSyncResult {
        val resolver = appContext.contentResolver
        val bytes = textContent.toByteArray(Charsets.UTF_8)

        // 1. Try overwriting our previously persisted single MediaStore URI in place ONLY if it is still live in Documents/
        val savedUriString = prefs.getString(KEY_SYNC_URI, null)
        if (!savedUriString.isNullOrBlank()) {
            val savedUri = runCatching { Uri.parse(savedUriString) }.getOrNull()
            if (savedUri != null && isUriAliveInDocuments(savedUri, requireNonEmpty = false) && tryWriteToUri(savedUri, bytes)) {
                return DocumentSyncResult.Success(PUBLIC_LOCATION_LABEL, System.currentTimeMillis())
            } else {
                prefs.edit().remove(KEY_SYNC_URI).apply()
            }
        }

        // 2. Locate an existing live app-owned `Documents/NotluHesap_Gecmis.txt` row if present
        val existingUri = findExistingOwnedMediaStoreUri(requireNonEmpty = false)
        if (existingUri != null && tryWriteToUri(existingUri, bytes)) {
            prefs.edit().putString(KEY_SYNC_URI, existingUri.toString()).apply()
            return DocumentSyncResult.Success(PUBLIC_LOCATION_LABEL, System.currentTimeMillis())
        }

        // 3. Create a brand-new single file directly inside Documents/ (zero permissions required!)
        val collection = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, SYNC_FILE_NAME)
            put(MediaStore.MediaColumns.MIME_TYPE, "text/plain")
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOCUMENTS)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val insertedUri = resolver.insert(collection, values)
            ?: return syncViaAppScopedDocumentsLegacy(textContent)

        val wrote = tryWriteToUri(insertedUri, bytes)
        val publishValues = ContentValues().apply {
            put(MediaStore.MediaColumns.IS_PENDING, 0)
        }
        runCatching { resolver.update(insertedUri, publishValues, null, null) }

        return if (wrote) {
            prefs.edit().putString(KEY_SYNC_URI, insertedUri.toString()).apply()
            DocumentSyncResult.Success(PUBLIC_LOCATION_LABEL, System.currentTimeMillis())
        } else {
            syncViaAppScopedDocumentsLegacy(textContent)
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun findExistingOwnedMediaStoreUri(requireNonEmpty: Boolean): Uri? {
        val resolver = appContext.contentResolver
        val collection = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.SIZE
        )
        val notTrashedClause = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            " AND ${MediaStore.MediaColumns.IS_TRASHED} = 0"
        } else {
            ""
        }
        val selection = "(${MediaStore.MediaColumns.DISPLAY_NAME} = ? OR ${MediaStore.MediaColumns.DISPLAY_NAME} LIKE ?) AND " +
            "(${MediaStore.MediaColumns.RELATIVE_PATH} = ? OR ${MediaStore.MediaColumns.RELATIVE_PATH} = ?)" +
            notTrashedClause
        val selectionArgs = arrayOf(
            SYNC_FILE_NAME,
            "$SYNC_FILE_PREFIX (%.txt",
            "${Environment.DIRECTORY_DOCUMENTS}/",
            Environment.DIRECTORY_DOCUMENTS
        )
        return runCatching {
            var fallbackUri: Uri? = null
            resolver.query(
                collection,
                projection,
                selection,
                selectionArgs,
                "${MediaStore.MediaColumns.DATE_MODIFIED} DESC, ${MediaStore.MediaColumns._ID} DESC"
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(0)
                    val name = cursor.getString(1).orEmpty()
                    val size = cursor.getLong(2)
                    val uri = ContentUris.withAppendedId(collection, id)
                    val hasContent = !requireNonEmpty || size > 0L ||
                        (appContext.contentResolver.openInputStream(uri)?.use { it.read() != -1 } == true)
                    if (hasContent) {
                        if (name.equals(SYNC_FILE_NAME, ignoreCase = true)) {
                            return@use uri
                        }
                        if (fallbackUri == null) {
                            fallbackUri = uri
                        }
                    }
                }
                fallbackUri
            }
        }.getOrNull()
    }

    private fun tryWriteToUri(uri: Uri, bytes: ByteArray): Boolean {
        return runCatching {
            val stream = appContext.contentResolver.openOutputStream(uri, "wt")
                ?: appContext.contentResolver.openOutputStream(uri, "w")
                ?: return false
            stream.use { out ->
                out.write(bytes)
                out.flush()
            }
            true
        }.getOrDefault(false)
    }

    private fun syncViaAppScopedDocumentsLegacy(textContent: String): DocumentSyncResult {
        val dir = appContext.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS) ?: appContext.filesDir
        if (!dir.exists()) dir.mkdirs()
        val file = File(dir, SYNC_FILE_NAME)
        file.writeText(textContent, Charsets.UTF_8)
        return DocumentSyncResult.Success("Documents/$SYNC_FILE_NAME", System.currentTimeMillis())
    }

    companion object {
        const val SYNC_FILE_PREFIX = "NotluHesap_Gecmis"
        const val SYNC_FILE_NAME = "${SYNC_FILE_PREFIX}.txt"
        const val PUBLIC_LOCATION_LABEL = "Documents/$SYNC_FILE_NAME"
        private const val PREFS_NAME = "notlu_hesap_doc_sync"
        private const val KEY_SYNC_URI = "documents_sync_uri"
        private const val KEY_SAF_BACKUP_URI = "saf_backup_uri"
        private const val KEY_LAST_SYNCED_HASH = "last_synced_content_hash"
        private const val KEY_LAST_IMPORTED_HASH = "last_imported_content_hash"
        private val KNOWN_SYNC_FILE_NAMES = listOf(
            SYNC_FILE_NAME,
            "$SYNC_FILE_PREFIX (1).txt",
            "$SYNC_FILE_PREFIX (2).txt",
            "$SYNC_FILE_PREFIX (3).txt",
            "$SYNC_FILE_PREFIX (4).txt",
            "$SYNC_FILE_PREFIX (5).txt"
        )

        internal fun computeContentHash(text: String): Long {
            // Fast 64-bit FNV-1a content digest (zero allocations, R8-safe)
            var h = -3750763034362895579L
            for (i in text.indices) {
                h = h xor text[i].code.toLong()
                h *= 1099511628211L
            }
            return if (h == 0L) 1L else h
        }
    }
}

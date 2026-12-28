package com.example.data.import

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import androidx.documentfile.provider.DocumentFile
import com.example.data.local.TrackEntity
import com.example.data.repository.BeatzRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

data class ImportResult(
    val importedCount: Int,
    val lyricsMatchedCount: Int,
    val trackIds: List<Long>,
    val folderCount: Int = 0,
    val accessDenied: Boolean = false,
    val errorMessage: String? = null
)

class AudioImporter(
    private val context: Context,
    private val repository: BeatzRepository
) {
    private val supportedExtensions = setOf("mp3", "flac", "wav", "ogg", "m4a", "aac", "opus")
    private val artworkCacheDir = File(context.filesDir, "album_art").apply { mkdirs() }

    fun requiredAudioPermission(): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

    fun hasAudioReadPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, requiredAudioPermission()) ==
            PackageManager.PERMISSION_GRANTED

    /**
     * Lightweight MediaStore scan across all device folders (including Download/).
     * Reads metadata directly from cursor columns to stay fast and avoid unnecessary disk writes.
     */
    suspend fun scanDeviceAudio(): ImportResult = withContext(Dispatchers.IO) {
        if (!hasAudioReadPermission()) {
            return@withContext ImportResult(
                importedCount = 0,
                lyricsMatchedCount = 0,
                trackIds = emptyList(),
                accessDenied = true,
                errorMessage = "Audio permission required to scan device folders"
            )
        }

        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.DISPLAY_NAME)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.YEAR)
            add(MediaStore.Audio.Media.TRACK)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.RELATIVE_PATH)
            } else {
                @Suppress("DEPRECATION")
                add(MediaStore.Audio.Media.DATA)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(MediaStore.Audio.Media.GENRE)
                add(MediaStore.Audio.Media.ALBUM_ARTIST)
            }
        }.toTypedArray()

        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 OR ${MediaStore.Audio.Media.DURATION} >= 1000"
        val albumArtBase = Uri.parse("content://media/external/audio/albumart")
        val trackIds = mutableListOf<Long>()
        val discoveredFolders = mutableSetOf<String>()
        var imported = 0

        try {
            context.contentResolver.query(
                collection,
                projection,
                selection,
                null,
                "${MediaStore.Audio.Media.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                val titleCol = cursor.getColumnIndex(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndex(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM_ID)
                val durCol = cursor.getColumnIndex(MediaStore.Audio.Media.DURATION)
                val yearCol = cursor.getColumnIndex(MediaStore.Audio.Media.YEAR)
                val trackNumCol = cursor.getColumnIndex(MediaStore.Audio.Media.TRACK)
                val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                } else -1
                @Suppress("DEPRECATION")
                val dataCol = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                } else -1
                val genreCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.GENRE)
                } else -1
                val albumArtistCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM_ARTIST)
                } else -1

                while (cursor.moveToNext()) {
                    val mediaId = cursor.getLong(idCol)
                    val fileName = cursor.getString(nameCol)?.takeIf { it.isNotBlank() } ?: continue
                    val ext = fileName.substringAfterLast('.', "").lowercase()
                    if (ext.isNotEmpty() && ext !in supportedExtensions) continue

                    val contentUri = ContentUris.withAppendedId(collection, mediaId)
                    val rawFolder = when {
                        relPathCol >= 0 -> cursor.getString(relPathCol)?.trim('/') ?: ""
                        dataCol >= 0 -> {
                            val dataPath = cursor.getString(dataCol).orEmpty()
                            File(dataPath).parentFile?.path?.substringAfter("/0/")?.trim('/') ?: ""
                        }
                        else -> ""
                    }
                    val folderPath = rawFolder.ifBlank { "Device Audio" }
                    val folderName = folderPath.substringAfterLast('/').ifBlank { "Device Audio" }
                    discoveredFolders += folderPath

                    val rawTitle = if (titleCol >= 0) cursor.getString(titleCol) else null
                    val title = rawTitle?.trim()?.takeIf { it.isNotEmpty() }
                        ?: fileName.substringBeforeLast('.')
                    val rawArtist = if (artistCol >= 0) cursor.getString(artistCol) else null
                    val artist = rawArtist?.trim()?.takeIf { it.isNotEmpty() && it != "<unknown>" }
                        ?: "Unknown Artist"
                    val rawAlbum = if (albumCol >= 0) cursor.getString(albumCol) else null
                    val album = rawAlbum?.trim()?.takeIf { it.isNotEmpty() && it != "<unknown>" }
                        ?: folderName
                    val albumId = if (albumIdCol >= 0 && !cursor.isNull(albumIdCol)) cursor.getLong(albumIdCol) else -1L
                    val artUri = if (albumId > 0L) ContentUris.withAppendedId(albumArtBase, albumId).toString() else null
                    val durationMs = if (durCol >= 0 && !cursor.isNull(durCol)) cursor.getLong(durCol).coerceAtLeast(0L) else 0L
                    val year = if (yearCol >= 0 && !cursor.isNull(yearCol)) cursor.getInt(yearCol).takeIf { it > 0 } else null
                    val rawTrackNum = if (trackNumCol >= 0 && !cursor.isNull(trackNumCol)) cursor.getInt(trackNumCol) else 0
                    val trackNumber = if (rawTrackNum > 0) rawTrackNum % 1000 else null
                    val genre = if (genreCol >= 0) cursor.getString(genreCol)?.trim().orEmpty() else ""
                    val albumArtist = if (albumArtistCol >= 0) cursor.getString(albumArtistCol)?.trim().orEmpty() else ""

                    val entity = TrackEntity(
                        contentUri = contentUri.toString(),
                        fileName = fileName,
                        folderPath = folderPath,
                        folderName = folderName,
                        durationMs = durationMs,
                        title = title,
                        artist = artist,
                        album = album,
                        artworkUri = artUri,
                        isDemo = false,
                        genre = genre,
                        year = year,
                        trackNumber = trackNumber,
                        albumArtist = albumArtist
                    )
                    val id = repository.upsertImportedTrack(entity, rawLrc = null)
                    if (id > 0L) {
                        trackIds.add(id)
                        imported++
                    }
                }
            }
        } catch (_: SecurityException) {
            return@withContext ImportResult(
                importedCount = imported,
                lyricsMatchedCount = 0,
                trackIds = trackIds,
                folderCount = discoveredFolders.size,
                accessDenied = true,
                errorMessage = "Audio permission was revoked or blocked"
            )
        } catch (e: Exception) {
            return@withContext ImportResult(
                importedCount = imported,
                lyricsMatchedCount = 0,
                trackIds = trackIds,
                folderCount = discoveredFolders.size,
                errorMessage = e.message ?: "Could not scan device music"
            )
        }

        ImportResult(
            importedCount = imported,
            lyricsMatchedCount = 0,
            trackIds = trackIds,
            folderCount = discoveredFolders.size
        )
    }

    suspend fun importFolder(treeUri: Uri): ImportResult = withContext(Dispatchers.IO) {
        val persisted = runCatching {
            context.contentResolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
            true
        }.getOrDefault(false)

        val root = runCatching { DocumentFile.fromTreeUri(context, treeUri) }.getOrNull()
            ?: return@withContext ImportResult(
                importedCount = 0,
                lyricsMatchedCount = 0,
                trackIds = emptyList(),
                accessDenied = true,
                errorMessage = "Android blocked access to this folder. Try Scan Device Music instead."
            )

        val rootFolderName = runCatching { root.name }.getOrNull() ?: extractReadableFolderName(treeUri)
        val audioEntries = mutableListOf<Triple<DocumentFile, String, String>>() // file, folderPath, folderName
        val lyricsByFolderAndBase = mutableMapOf<String, Uri>() // "folderPath/baseName" -> lrc uri
        val discoveredFolders = mutableSetOf<String>()
        var hitSecurityError = false

        fun walk(dir: DocumentFile, relativePath: String, displayFolderName: String) {
            val children = try {
                dir.listFiles()
            } catch (_: SecurityException) {
                hitSecurityError = true
                return
            } catch (_: Exception) {
                return
            }
            for (child in children) {
                val name = runCatching { child.name }.getOrNull() ?: continue
                if (runCatching { child.isDirectory }.getOrDefault(false)) {
                    val subPath = if (relativePath.isBlank()) name else "$relativePath/$name"
                    walk(child, subPath, name)
                } else if (runCatching { child.isFile }.getOrDefault(false)) {
                    val ext = name.substringAfterLast('.', "").lowercase()
                    val base = name.substringBeforeLast('.').lowercase()
                    if (ext in supportedExtensions) {
                        val fp = relativePath.ifBlank { rootFolderName }
                        discoveredFolders += fp
                        audioEntries.add(Triple(child, fp, displayFolderName))
                    } else if (ext == "lrc") {
                        lyricsByFolderAndBase["${relativePath.ifBlank { rootFolderName }}/$base"] = child.uri
                    }
                }
            }
        }

        walk(root, rootFolderName, rootFolderName)

        if (audioEntries.isEmpty() && (hitSecurityError || !persisted && !runCatching { root.canRead() }.getOrDefault(false))) {
            return@withContext ImportResult(
                importedCount = 0,
                lyricsMatchedCount = 0,
                trackIds = emptyList(),
                accessDenied = true,
                errorMessage = "Could not read this folder. Try Scan Device Music to import all folders."
            )
        }

        var imported = 0
        var lyricsMatched = 0
        val trackIds = mutableListOf<Long>()

        for ((docFile, folderPath, folderName) in audioEntries) {
            val fileName = runCatching { docFile.name }.getOrNull() ?: "Track"
            val baseName = fileName.substringBeforeLast('.').lowercase()
            val lrcUri = lyricsByFolderAndBase["$folderPath/$baseName"]
            val rawLrc = lrcUri?.let { readTextSafely(it) }
            if (!rawLrc.isNullOrBlank()) lyricsMatched++

            val track = buildTrackEntity(
                uri = docFile.uri,
                fileName = fileName,
                folderPath = folderPath,
                folderName = folderName
            )
            val id = repository.upsertImportedTrack(track, rawLrc)
            if (id > 0L) {
                trackIds.add(id)
                imported++
            }
        }

        ImportResult(
            importedCount = imported,
            lyricsMatchedCount = lyricsMatched,
            trackIds = trackIds,
            folderCount = discoveredFolders.size,
            accessDenied = hitSecurityError && imported == 0
        )
    }

    suspend fun importFiles(uris: List<Uri>): ImportResult = withContext(Dispatchers.IO) {
        if (uris.isEmpty()) return@withContext ImportResult(0, 0, emptyList())
        val trackIds = mutableListOf<Long>()
        var imported = 0

        for (uri in uris) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val doc = runCatching { DocumentFile.fromSingleUri(context, uri) }.getOrNull()
            val fileName = runCatching { doc?.name }.getOrNull()
                ?: uri.lastPathSegment?.substringAfterLast('/')
                ?: "Audio Track"
            val ext = fileName.substringAfterLast('.', "").lowercase()
            if (ext.isNotEmpty() && ext !in supportedExtensions) continue

            val folderName = extractParentFolder(uri)
            val track = buildTrackEntity(
                uri = uri,
                fileName = fileName,
                folderPath = folderName,
                folderName = folderName
            )
            val id = repository.upsertImportedTrack(track, rawLrc = null)
            if (id > 0L) {
                trackIds.add(id)
                imported++
            }
        }

        ImportResult(imported, 0, trackIds)
    }

    private fun buildTrackEntity(
        uri: Uri,
        fileName: String,
        folderPath: String,
        folderName: String
    ): TrackEntity {
        val retriever = MediaMetadataRetriever()
        var title = fileName.substringBeforeLast('.')
        var artist = "Unknown Artist"
        var album = folderName.ifBlank { "Local Audio" }
        var genre = ""
        var year: Int? = null
        var trackNumber: Int? = null
        var albumArtist = ""
        var durationMs = 0L
        var artUri: String? = null

        try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.trim()?.takeIf { it.isNotEmpty() }?.let { title = it }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?.trim()?.takeIf { it.isNotEmpty() }?.let { artist = it }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                ?.trim()?.takeIf { it.isNotEmpty() }?.let { album = it }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE)
                ?.trim()?.takeIf { it.isNotEmpty() }?.let { genre = it }
            year = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_YEAR)
                ?.trim()?.take(4)?.toIntOrNull()
            trackNumber = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER)
                ?.trim()?.substringBefore('/')?.toIntOrNull()
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST)
                ?.trim()?.takeIf { it.isNotEmpty() }?.let { albumArtist = it }
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L

            val embedded = retriever.embeddedPicture
            if (embedded != null && embedded.isNotEmpty()) {
                val hash = sha256Short(uri.toString())
                val outFile = File(artworkCacheDir, "art_$hash.jpg")
                if (!outFile.exists()) {
                    FileOutputStream(outFile).use { it.write(embedded) }
                }
                artUri = Uri.fromFile(outFile).toString()
            }
        } catch (_: Exception) {
            // Keep filename-based fallbacks cleanly for unsupported codecs/containers
        } finally {
            runCatching { retriever.release() }
        }

        return TrackEntity(
            contentUri = uri.toString(),
            fileName = fileName,
            folderPath = folderPath,
            folderName = folderName,
            durationMs = durationMs,
            title = title,
            artist = artist,
            album = album,
            artworkUri = artUri,
            isDemo = false,
            genre = genre,
            year = year,
            trackNumber = trackNumber,
            albumArtist = albumArtist
        )
    }

    private fun readTextSafely(uri: Uri): String? {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        }.getOrNull()
    }

    private fun extractReadableFolderName(uri: Uri): String {
        val docId = runCatching { DocumentsContract.getTreeDocumentId(uri) }.getOrNull()
        return docId?.substringAfter(':')?.substringAfterLast('/')?.takeIf { it.isNotBlank() } ?: "Music"
    }

    private fun extractParentFolder(uri: Uri): String {
        val docId = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull()
        val path = docId?.substringAfter(':') ?: return "Imported Files"
        val parent = path.substringBeforeLast('/', "")
        return parent.substringAfterLast('/').takeIf { it.isNotBlank() } ?: "Imported Files"
    }

    suspend fun saveCustomArtwork(trackId: Long, sourceUri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val outFile = File(artworkCacheDir, "custom_${trackId}_${System.currentTimeMillis()}.jpg")
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(outFile).use { output ->
                    input.copyTo(output)
                }
            } ?: return@runCatching null
            Uri.fromFile(outFile).toString()
        }.getOrNull()
    }

    private fun sha256Short(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return digest.take(8).joinToString("") { "%02x".format(it) }
    }
}

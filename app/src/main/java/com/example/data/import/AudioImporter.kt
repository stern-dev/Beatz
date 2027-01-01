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
import com.example.data.local.LyricEntity
import com.example.data.local.TrackEntity
import com.example.data.power.AudioInfoInspector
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
    val errorMessage: String? = null,
    val cueSplitCount: Int = 0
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
        val sidecarLrcByFolderBase = queryVisibleSidecarLrcFiles()
        val trackIds = mutableListOf<Long>()
        val discoveredFolders = mutableSetOf<String>()
        var imported = 0
        var lyricsMatched = 0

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
                    val dataPath = if (dataCol >= 0) cursor.getString(dataCol).orEmpty() else ""
                    val rawFolder = when {
                        relPathCol >= 0 -> cursor.getString(relPathCol)?.trim('/') ?: ""
                        dataCol >= 0 -> File(dataPath).parentFile?.path?.substringAfter("/0/")?.trim('/') ?: ""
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

                    val baseName = fileName.substringBeforeLast('.').lowercase()
                    val sidecarUri = sidecarLrcByFolderBase["${folderPath.lowercase()}/$baseName"]
                        ?: findSiblingLrcFileUri(dataPath, baseName)
                    val sidecarText = sidecarUri?.let { readTextSafely(it) }?.takeIf { it.isNotBlank() }

                    val id = repository.upsertImportedTrack(
                        track = entity,
                        rawLrc = sidecarText,
                        lyricSource = LyricEntity.SOURCE_SIDECAR
                    )
                    if (id > 0L) {
                        trackIds.add(id)
                        imported++
                        if (sidecarText != null) {
                            lyricsMatched++
                        } else {
                            // Try embedded lyrics only if track has no sidecar/manual lyrics yet
                            val embeddedText = EmbeddedLyricsExtractor.extractLyrics(context, contentUri, ext)
                            if (!embeddedText.isNullOrBlank()) {
                                val updated = repository.maybeUpsertScannedLyrics(
                                    trackId = id,
                                    rawLrc = embeddedText,
                                    lyricSource = LyricEntity.SOURCE_EMBEDDED
                                )
                                if (updated) lyricsMatched++
                            }
                        }
                    }
                }
            }
        } catch (_: SecurityException) {
            return@withContext ImportResult(
                importedCount = imported,
                lyricsMatchedCount = lyricsMatched,
                trackIds = trackIds,
                folderCount = discoveredFolders.size,
                accessDenied = true,
                errorMessage = "Audio permission was revoked or blocked"
            )
        } catch (e: Exception) {
            return@withContext ImportResult(
                importedCount = imported,
                lyricsMatchedCount = lyricsMatched,
                trackIds = trackIds,
                folderCount = discoveredFolders.size,
                errorMessage = e.message ?: "Could not scan device music"
            )
        }

        ImportResult(
            importedCount = imported,
            lyricsMatchedCount = lyricsMatched,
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
        val cueEntries = mutableListOf<Triple<DocumentFile, String, String>>() // cue file, folderPath, folderName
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
                    val fp = relativePath.ifBlank { rootFolderName }
                    when {
                        ext in supportedExtensions -> {
                            discoveredFolders += fp
                            audioEntries.add(Triple(child, fp, displayFolderName))
                        }
                        ext == "cue" -> {
                            cueEntries.add(Triple(child, fp, displayFolderName))
                        }
                        ext == "lrc" -> {
                            lyricsByFolderAndBase["$fp/$base"] = child.uri
                        }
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
        var cueSplitCount = 0
        var lyricsMatched = 0
        val trackIds = mutableListOf<Long>()
        val consumedByCue = mutableSetOf<String>()

        // Index audio files by folder for fast case-insensitive .cue resolution
        val audioByFolderExact = mutableMapOf<String, Triple<DocumentFile, String, String>>()
        val audioByFolderBase = mutableMapOf<String, Triple<DocumentFile, String, String>>()
        for (entry in audioEntries) {
            val fName = runCatching { entry.first.name }.getOrNull()?.lowercase() ?: continue
            val fBase = fName.substringBeforeLast('.')
            audioByFolderExact["${entry.second}/$fName"] = entry
            audioByFolderBase.putIfAbsent("${entry.second}/$fBase", entry)
        }

        // Process .cue sheets first so split album rips become individual virtual tracks
        val masterMetaCache = mutableMapOf<String, TrackEntity>()
        for ((cueDoc, folderPath, folderName) in cueEntries) {
            val sheet = CueSheetParser.readAndParse(context, cueDoc.uri) ?: continue
            for (cueTrack in sheet.tracks) {
                val refFileName = cueTrack.fileRef.substringAfterLast('/').substringAfterLast('\\').lowercase()
                val refBase = refFileName.substringBeforeLast('.')
                val matched = audioByFolderExact["$folderPath/$refFileName"]
                    ?: audioByFolderBase["$folderPath/$refBase"]
                    ?: continue
                val audioDoc = matched.first
                val audioUriStr = audioDoc.uri.toString()
                val audioFileName = runCatching { audioDoc.name }.getOrNull() ?: refFileName
                val master = masterMetaCache.getOrPut(audioUriStr) {
                    buildTrackEntity(
                        uri = audioDoc.uri,
                        fileName = audioFileName,
                        folderPath = folderPath,
                        folderName = folderName
                    )
                }

                val safeStart = cueTrack.clipStartMs.coerceAtLeast(0L)
                val effectiveEnd = cueTrack.clipEndMs?.takeIf { it > safeStart }
                    ?: master.durationMs.takeIf { it > safeStart }
                val segDuration = if (effectiveEnd != null) {
                    (effectiveEnd - safeStart).coerceAtLeast(1000L)
                } else {
                    0L
                }
                val syntheticUri = "$audioUriStr#cue=${cueTrack.trackNumber.toString().padStart(2, '0')}"
                val splitEntity = master.copy(
                    id = 0L,
                    contentUri = syntheticUri,
                    title = cueTrack.title,
                    artist = cueTrack.artist,
                    album = cueTrack.album.ifBlank { master.album },
                    albumArtist = cueTrack.albumArtist.ifBlank { master.albumArtist },
                    genre = cueTrack.genre.ifBlank { master.genre },
                    year = cueTrack.year ?: master.year,
                    trackNumber = cueTrack.trackNumber,
                    durationMs = segDuration,
                    clipStartMs = safeStart,
                    clipEndMs = cueTrack.clipEndMs?.takeIf { it > safeStart },
                    sourceUri = audioUriStr,
                    cueSheetUri = cueDoc.uri.toString()
                )
                val id = repository.upsertImportedTrack(splitEntity, null, LyricEntity.SOURCE_SIDECAR)
                if (id > 0L) {
                    trackIds.add(id)
                    imported++
                    cueSplitCount++
                    consumedByCue += audioUriStr
                }
            }
        }

        // Import remaining regular audio files (skipping unsplit masters already handled by .cue)
        for ((docFile, folderPath, folderName) in audioEntries) {
            if (docFile.uri.toString() in consumedByCue) continue
            val fileName = runCatching { docFile.name }.getOrNull() ?: "Track"
            val ext = fileName.substringAfterLast('.', "").lowercase()
            val baseName = fileName.substringBeforeLast('.').lowercase()
            val lrcUri = lyricsByFolderAndBase["$folderPath/$baseName"]
            val sidecarLrc = lrcUri?.let { readTextSafely(it) }?.takeIf { it.isNotBlank() }
            val resolvedLrc = sidecarLrc ?: EmbeddedLyricsExtractor.extractLyrics(context, docFile.uri, ext)
            val resolvedSource = if (sidecarLrc != null) LyricEntity.SOURCE_SIDECAR else LyricEntity.SOURCE_EMBEDDED
            if (!resolvedLrc.isNullOrBlank()) lyricsMatched++

            val track = buildTrackEntity(
                uri = docFile.uri,
                fileName = fileName,
                folderPath = folderPath,
                folderName = folderName
            )
            val id = repository.upsertImportedTrack(track, resolvedLrc, resolvedSource)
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
            accessDenied = hitSecurityError && imported == 0,
            cueSplitCount = cueSplitCount
        )
    }

    suspend fun importFiles(uris: List<Uri>): ImportResult = withContext(Dispatchers.IO) {
        if (uris.isEmpty()) return@withContext ImportResult(0, 0, emptyList())
        val trackIds = mutableListOf<Long>()
        var imported = 0
        var lyricsMatched = 0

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
            val embeddedLrc = EmbeddedLyricsExtractor.extractLyrics(context, uri, ext)
            val id = repository.upsertImportedTrack(
                track = track,
                rawLrc = embeddedLrc,
                lyricSource = LyricEntity.SOURCE_EMBEDDED
            )
            if (id > 0L) {
                trackIds.add(id)
                imported++
                if (!embeddedLrc.isNullOrBlank()) lyricsMatched++
            }
        }

        ImportResult(imported, lyricsMatched, trackIds)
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

            val mime = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE).orEmpty()
            val embedded = if (AudioInfoInspector.supportsEmbeddedPicture(mime, fileName)) {
                runCatching { retriever.embeddedPicture }.getOrNull()
            } else {
                null
            }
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

    suspend fun restoreDefaultArtwork(track: TrackEntity): String? = withContext(Dispatchers.IO) {
        runCatching {
            artworkCacheDir.listFiles { f -> f.name.startsWith("custom_${track.id}_") }?.forEach { it.delete() }
            val contentUri = runCatching { Uri.parse(track.effectiveSourceUri) }.getOrNull() ?: return@runCatching null

            // Try MediaStore album art lookup for device-scanned audio
            if (contentUri.scheme == "content" && contentUri.authority == MediaStore.AUTHORITY) {
                val projection = arrayOf(MediaStore.Audio.Media.ALBUM_ID)
                val albumId = context.contentResolver.query(contentUri, projection, null, null, null)?.use { c ->
                    val col = c.getColumnIndex(MediaStore.Audio.Media.ALBUM_ID)
                    if (c.moveToFirst() && col >= 0 && !c.isNull(col)) c.getLong(col) else -1L
                } ?: -1L
                if (albumId > 0L) {
                    return@runCatching ContentUris.withAppendedId(
                        Uri.parse("content://media/external/audio/albumart"),
                        albumId
                    ).toString()
                }
            }

            // Otherwise re-check embedded artwork cache
            val hash = sha256Short(track.contentUri)
            val cachedFile = File(artworkCacheDir, "art_$hash.jpg")
            if (cachedFile.exists()) return@runCatching Uri.fromFile(cachedFile).toString()

            if (!track.isDemo) {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(context, contentUri)
                    val mime = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE).orEmpty()
                    val embedded = if (AudioInfoInspector.supportsEmbeddedPicture(mime, track.fileName)) {
                        runCatching { retriever.embeddedPicture }.getOrNull()
                    } else {
                        null
                    }
                    if (embedded != null && embedded.isNotEmpty()) {
                        FileOutputStream(cachedFile).use { it.write(embedded) }
                        return@runCatching Uri.fromFile(cachedFile).toString()
                    }
                } finally {
                    runCatching { retriever.release() }
                }
            }
            null
        }.getOrNull()
    }

    private fun queryVisibleSidecarLrcFiles(): Map<String, Uri> {
        val result = mutableMapOf<String, Uri>()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return result
        runCatching {
            val filesUri = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
            val projection = arrayOf(
                MediaStore.Files.FileColumns._ID,
                MediaStore.Files.FileColumns.DISPLAY_NAME,
                MediaStore.Files.FileColumns.RELATIVE_PATH
            )
            val selection = "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE ?"
            val args = arrayOf("%.lrc")
            context.contentResolver.query(filesUri, projection, selection, args, null)?.use { c ->
                val idCol = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                val nameCol = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DISPLAY_NAME)
                val relCol = c.getColumnIndex(MediaStore.Files.FileColumns.RELATIVE_PATH)
                while (c.moveToNext()) {
                    val name = c.getString(nameCol)?.takeIf { it.isNotBlank() } ?: continue
                    val base = name.substringBeforeLast('.').lowercase()
                    val folder = (if (relCol >= 0) c.getString(relCol) else null)?.trim('/')?.lowercase().orEmpty()
                    if (base.isNotEmpty()) {
                        result["$folder/$base"] = ContentUris.withAppendedId(filesUri, c.getLong(idCol))
                    }
                }
            }
        }
        return result
    }

    private fun findSiblingLrcFileUri(audioDataPath: String, baseNameLower: String): Uri? {
        if (audioDataPath.isBlank()) return null
        return runCatching {
            val parent = File(audioDataPath).parentFile ?: return@runCatching null
            val direct = File(parent, "${File(audioDataPath).nameWithoutExtension}.lrc")
            if (direct.exists() && direct.canRead()) return@runCatching Uri.fromFile(direct)
            parent.listFiles { f ->
                f.isFile && f.extension.equals("lrc", ignoreCase = true) &&
                    f.nameWithoutExtension.equals(baseNameLower, ignoreCase = true)
            }?.firstOrNull()?.takeIf { it.canRead() }?.let { Uri.fromFile(it) }
        }.getOrNull()
    }

    private fun sha256Short(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return digest.take(8).joinToString("") { "%02x".format(it) }
    }
}

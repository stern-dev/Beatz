package com.example.data.import

import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.DocumentsContract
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
    val trackIds: List<Long>
)

class AudioImporter(
    private val context: Context,
    private val repository: BeatzRepository
) {
    private val supportedExtensions = setOf("mp3", "flac", "wav", "ogg", "m4a", "aac", "opus")
    private val artworkCacheDir = File(context.filesDir, "album_art").apply { mkdirs() }

    suspend fun importFolder(treeUri: Uri): ImportResult = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        val root = DocumentFile.fromTreeUri(context, treeUri)
            ?: return@withContext ImportResult(0, 0, emptyList())

        val rootFolderName = root.name ?: extractReadableFolderName(treeUri)
        val audioEntries = mutableListOf<Triple<DocumentFile, String, String>>() // file, folderPath, folderName
        val lyricsByFolderAndBase = mutableMapOf<String, Uri>() // "folderPath/baseName" -> lrc uri

        fun walk(dir: DocumentFile, relativePath: String, displayFolderName: String) {
            val children = dir.listFiles()
            for (child in children) {
                val name = child.name ?: continue
                if (child.isDirectory) {
                    val subPath = if (relativePath.isBlank()) name else "$relativePath/$name"
                    walk(child, subPath, name)
                } else if (child.isFile) {
                    val ext = name.substringAfterLast('.', "").lowercase()
                    val base = name.substringBeforeLast('.').lowercase()
                    if (ext in supportedExtensions) {
                        audioEntries.add(Triple(child, relativePath.ifBlank { rootFolderName }, displayFolderName))
                    } else if (ext == "lrc") {
                        lyricsByFolderAndBase["${relativePath.ifBlank { rootFolderName }}/$base"] = child.uri
                    }
                }
            }
        }

        walk(root, rootFolderName, rootFolderName)

        var imported = 0
        var lyricsMatched = 0
        val trackIds = mutableListOf<Long>()

        for ((docFile, folderPath, folderName) in audioEntries) {
            val fileName = docFile.name ?: "Track"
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

        ImportResult(imported, lyricsMatched, trackIds)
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
            val doc = DocumentFile.fromSingleUri(context, uri)
            val fileName = doc?.name ?: uri.lastPathSegment?.substringAfterLast('/') ?: "Audio Track"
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
            isDemo = false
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

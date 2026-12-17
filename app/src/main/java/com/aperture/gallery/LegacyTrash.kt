package com.aperture.gallery

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Android 8-10 have no system-wide MediaStore trash. The legacy edition moves deleted files
 * into an app-owned trash folder and keeps the original path/metadata in a small JSON index,
 * so Recently deleted can show thumbnails, restore files and permanently delete them.
 */
data class LegacyTrashEntry(
    val id: Long,
    val trashName: String,
    val originalPath: String,
    val displayName: String,
    val mime: String,
    val isVideo: Boolean,
    val dateTakenMs: Long,
    val size: Long,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val bucket: String,
    val deletedAtSec: Long
)

private const val LEGACY_TRASH_INDEX = "index.json"
private const val LEGACY_TRASH_RETENTION_SEC = 30L * 24L * 60L * 60L
private val legacyTrashLock = Any()

private fun legacyTrashDir(context: Context): File =
    File(context.filesDir, "trash").apply { mkdirs() }

private fun legacyTrashFile(context: Context, name: String): File =
    File(legacyTrashDir(context), name)

private fun LegacyTrashEntry.toJson(): JSONObject = JSONObject().apply {
    put("id", id)
    put("trashName", trashName)
    put("originalPath", originalPath)
    put("displayName", displayName)
    put("mime", mime)
    put("isVideo", isVideo)
    put("dateTakenMs", dateTakenMs)
    put("size", size)
    put("durationMs", durationMs)
    put("width", width)
    put("height", height)
    put("bucket", bucket)
    put("deletedAtSec", deletedAtSec)
}

private fun parseLegacyTrashEntry(json: JSONObject): LegacyTrashEntry = LegacyTrashEntry(
    id = json.getLong("id"),
    trashName = json.getString("trashName"),
    originalPath = json.getString("originalPath"),
    displayName = json.optString("displayName", "Untitled"),
    mime = json.optString("mime", "image/*"),
    isVideo = json.optBoolean("isVideo", false),
    dateTakenMs = json.optLong("dateTakenMs", 0L),
    size = json.optLong("size", 0L),
    durationMs = json.optLong("durationMs", 0L),
    width = json.optInt("width", 0),
    height = json.optInt("height", 0),
    bucket = json.optString("bucket", ""),
    deletedAtSec = json.optLong("deletedAtSec", 0L)
)

private fun readLegacyTrashIndex(context: Context): MutableList<LegacyTrashEntry> {
    val file = File(legacyTrashDir(context), LEGACY_TRASH_INDEX)
    if (!file.exists()) return mutableListOf()
    return runCatching {
        val array = JSONArray(file.readText())
        (0 until array.length()).mapNotNull { i ->
            runCatching { parseLegacyTrashEntry(array.getJSONObject(i)) }.getOrNull()
        }.toMutableList()
    }.getOrDefault(mutableListOf())
}

private fun writeLegacyTrashIndex(context: Context, entries: List<LegacyTrashEntry>) {
    val dir = legacyTrashDir(context)
    val file = File(dir, LEGACY_TRASH_INDEX)
    val array = JSONArray()
    entries.forEach { array.put(it.toJson()) }
    runCatching {
        val tmp = File(dir, "$LEGACY_TRASH_INDEX.tmp")
        tmp.writeText(array.toString())
        if (!tmp.renameTo(file)) {
            file.writeText(array.toString())
            tmp.delete()
        }
    }
}

private fun uniqueLegacyFile(dir: File, name: String): File {
    var file = File(dir, name)
    if (!file.exists()) return file
    val dot = name.lastIndexOf('.')
    val base = if (dot > 0) name.substring(0, dot) else name
    val ext = if (dot > 0) name.substring(dot) else ""
    var index = 1
    while (file.exists()) {
        file = File(dir, "${base}_$index$ext")
        index++
    }
    return file
}

private fun moveLegacyFile(source: File, target: File): Boolean {
    runCatching { target.parentFile?.mkdirs() }
    if (source.renameTo(target)) return true
    val copied = runCatching {
        source.inputStream().use { input ->
            target.outputStream().use { output -> input.copyTo(output) }
        }
        source.delete() || !source.exists()
    }.getOrDefault(false)
    if (!copied) runCatching { target.delete() }
    return copied
}

private fun scanLegacyFile(context: Context, file: File, mime: String): Uri? {
    var scanned: Uri? = null
    val latch = CountDownLatch(1)
    val started = runCatching {
        MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), arrayOf(mime)) { _, uri ->
            scanned = uri
            latch.countDown()
        }
        true
    }.getOrDefault(false)
    if (!started) return null
    runCatching { latch.await(3, TimeUnit.SECONDS) }
    return scanned
}

private fun insertLegacyMediaRow(
    context: Context,
    file: File,
    entry: LegacyTrashEntry,
    dateMillis: Long
): Uri? {
    val collection = if (entry.isVideo) {
        MediaStore.Video.Media.EXTERNAL_CONTENT_URI
    } else {
        MediaStore.Images.Media.EXTERNAL_CONTENT_URI
    }
    val sec = (dateMillis / 1000L).coerceAtLeast(0L)
    val values = ContentValues().apply {
        @Suppress("DEPRECATION")
        put(MediaStore.MediaColumns.DATA, file.absolutePath)
        put(MediaStore.MediaColumns.DISPLAY_NAME, file.name)
        put(MediaStore.MediaColumns.MIME_TYPE, entry.mime)
        put(MediaStore.MediaColumns.TITLE, file.nameWithoutExtension)
        put(MediaStore.MediaColumns.DATE_ADDED, sec)
        put(MediaStore.MediaColumns.DATE_MODIFIED, sec)
    }
    return runCatching { context.contentResolver.insert(collection, values) }.getOrNull()
}

/** Indexes a file that was moved or restored on disk, preserving its original gallery date. */
private fun indexLegacyFile(
    context: Context,
    file: File,
    entry: LegacyTrashEntry,
    oldUri: Uri? = null,
    oldPath: String? = null
) {
    if (oldUri != null) {
        val removed = runCatching {
            context.contentResolver.delete(oldUri, null, null) > 0
        }.getOrDefault(false)
        if (!removed && oldPath != null) {
            // The file is already gone from oldPath; a scan lets MediaProvider drop the stale row.
            MediaScannerConnection.scanFile(context, arrayOf(oldPath), null, null)
        }
    }
    val scanned = scanLegacyFile(context, file, entry.mime)
    val uri = scanned ?: insertLegacyMediaRow(context, file, entry, entry.dateTakenMs)
    if (uri != null) {
        val sec = (entry.dateTakenMs / 1000L).coerceAtLeast(0L)
        if (sec > 0) {
            runCatching {
                context.contentResolver.update(
                    uri,
                    ContentValues().apply {
                        put(MediaStore.MediaColumns.DATE_ADDED, sec)
                        put(MediaStore.MediaColumns.DATE_MODIFIED, sec)
                    },
                    null,
                    null
                )
            }
        }
    }
}

private fun pruneLegacyTrash(context: Context, entries: MutableList<LegacyTrashEntry>): Boolean {
    val nowSec = System.currentTimeMillis() / 1000L
    var changed = false
    val keep = ArrayList<LegacyTrashEntry>(entries.size)
    for (entry in entries) {
        val file = legacyTrashFile(context, entry.trashName)
        val expired = entry.deletedAtSec > 0L &&
            nowSec >= entry.deletedAtSec + LEGACY_TRASH_RETENTION_SEC
        if (!file.exists() || expired) {
            if (file.exists()) runCatching { file.delete() }
            changed = true
        } else {
            keep += entry
        }
    }
    if (changed) {
        entries.clear()
        entries.addAll(keep)
    }
    return changed
}

/** Entries in the app-managed trash mapped to MediaItems for Recently deleted. */
fun legacyQueryTrash(context: Context): List<MediaItem> = synchronized(legacyTrashLock) {
    val entries = readLegacyTrashIndex(context)
    val changed = pruneLegacyTrash(context, entries)
    if (changed) writeLegacyTrashIndex(context, entries)
    return entries.mapNotNull { entry ->
        val file = legacyTrashFile(context, entry.trashName)
        if (!file.exists()) return@mapNotNull null
        val bucket = entry.bucket.ifBlank {
            entry.originalPath.substringBeforeLast('/', "").substringAfterLast('/').ifBlank { "Other" }
        }
        MediaItem(
            id = entry.id,
            uri = Uri.fromFile(file),
            name = entry.displayName,
            mime = entry.mime,
            isVideo = entry.isVideo,
            dateMillis = entry.dateTakenMs,
            durationMs = entry.durationMs,
            width = entry.width,
            height = entry.height,
            size = file.length().takeIf { it > 0L } ?: entry.size,
            bucket = bucket,
            path = entry.originalPath,
            isFavourite = false,
            volumeName = "external",
            dateExpiresSec = entry.deletedAtSec + LEGACY_TRASH_RETENTION_SEC,
            filePath = file.absolutePath,
            legacyTrash = entry
        )
    }.sortedByDescending { it.legacyTrash?.deletedAtSec ?: 0L }
}

/** Moves items into the app trash. Returns the items that could not be moved. */
fun legacyTrashItems(context: Context, targets: List<MediaItem>): List<MediaItem> = synchronized(legacyTrashLock) {
    val dir = legacyTrashDir(context)
    val entries = readLegacyTrashIndex(context)
    pruneLegacyTrash(context, entries)
    val failed = ArrayList<MediaItem>()
    val nowMs = System.currentTimeMillis()
    val nowSec = nowMs / 1000L
    var counter = 0
    for (item in targets) {
        val rawPath = item.filePath.ifBlank { item.path }
        val source = if (rawPath.startsWith('/')) {
            File(rawPath)
        } else {
            File(Environment.getExternalStorageDirectory(), rawPath)
        }
        if (!source.exists() || !source.isFile) {
            failed += item
            continue
        }
        var newId = -(nowMs * 1000L + counter)
        while (entries.any { it.id == newId }) newId--
        counter++
        val safeName = item.name.replace('/', '_').replace('\\', '_').ifBlank { "item" }
        var trashName = "${nowSec}_${-newId}_$safeName"
        var target = File(dir, trashName)
        if (target.exists()) {
            target = uniqueLegacyFile(dir, trashName)
            trashName = target.name
        }
        if (!moveLegacyFile(source, target)) {
            failed += item
            continue
        }
        val removedRow = runCatching {
            context.contentResolver.delete(item.uri, null, null) > 0
        }.getOrDefault(false)
        if (!removedRow) {
            MediaScannerConnection.scanFile(context, arrayOf(source.absolutePath), null, null)
        }
        val entry = LegacyTrashEntry(
            id = newId,
            trashName = trashName,
            originalPath = source.absolutePath,
            displayName = item.name,
            mime = item.mime,
            isVideo = item.isVideo,
            dateTakenMs = item.dateMillis,
            size = target.length().takeIf { it > 0L } ?: item.size,
            durationMs = item.durationMs,
            width = item.width,
            height = item.height,
            bucket = item.bucket,
            deletedAtSec = nowSec
        )
        entries += entry
    }
    writeLegacyTrashIndex(context, entries)
    failed
}

/** Restores items from the app trash to their original folders and rescans them. */
fun legacyRestoreItems(context: Context, targets: List<MediaItem>): Pair<Int, Int> = synchronized(legacyTrashLock) {
    val entries = readLegacyTrashIndex(context)
    var restored = 0
    var failed = 0
    for (item in targets) {
        val entry = item.legacyTrash
        if (entry == null) {
            failed++
            continue
        }
        val index = entries.indexOfFirst { it.id == entry.id }
        val current = entries.getOrNull(index)
        val trashFile = legacyTrashFile(context, current?.trashName ?: entry.trashName)
        if (current == null || !trashFile.exists()) {
            if (index >= 0) {
                entries.removeAt(index)
                writeLegacyTrashIndex(context, entries)
            }
            failed++
            continue
        }
        val requested = File(current.originalPath)
        val target = if (requested.exists()) uniqueLegacyFile(requested.parentFile ?: legacyTrashDir(context), requested.name) else requested
        if (!moveLegacyFile(trashFile, target)) {
            failed++
            continue
        }
        entries.removeAt(index)
        writeLegacyTrashIndex(context, entries)
        val updated = current.copy(
            originalPath = target.absolutePath,
            displayName = target.name
        )
        indexLegacyFile(context, target, updated)
        restored++
    }
    restored to failed
}

/** Permanently deletes items held in the app trash. */
fun legacyDeletePermanently(context: Context, targets: List<MediaItem>): Int = synchronized(legacyTrashLock) {
    val entries = readLegacyTrashIndex(context)
    var deleted = 0
    for (item in targets) {
        val entry = item.legacyTrash ?: continue
        val index = entries.indexOfFirst { it.id == entry.id }
        val current = entries.getOrNull(index) ?: entry
        val file = legacyTrashFile(context, current.trashName)
        runCatching { if (file.exists()) file.delete() }
        if (index >= 0) entries.removeAt(index)
        deleted++
    }
    writeLegacyTrashIndex(context, entries)
    deleted
}

/** Moves live items between folders using legacy storage paths. Returns failed items. */
fun legacyMoveItems(
    context: Context,
    targets: List<MediaItem>,
    album: String,
    forcePictures: Boolean
): List<MediaItem> = synchronized(legacyTrashLock) {
    val failed = ArrayList<MediaItem>()
    for (item in targets) {
        val rawPath = item.filePath.ifBlank { item.path }
        val source = if (rawPath.startsWith('/')) File(rawPath) else File(Environment.getExternalStorageDirectory(), rawPath)
        if (!source.exists() || !source.isFile) {
            failed += item
            continue
        }
        val dirBase = if (item.isVideo && !forcePictures) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES
        val dir = File(Environment.getExternalStoragePublicDirectory(dirBase), album).apply { mkdirs() }
        if (runCatching { source.parentFile?.canonicalPath == dir.canonicalPath }.getOrDefault(false)) {
            continue
        }
        val target = uniqueLegacyFile(dir, source.name)
        if (!moveLegacyFile(source, target)) {
            failed += item
            continue
        }
        val entry = LegacyTrashEntry(
            id = item.id,
            trashName = target.name,
            originalPath = target.absolutePath,
            displayName = target.name,
            mime = item.mime,
            isVideo = item.isVideo,
            dateTakenMs = item.dateMillis,
            size = target.length().takeIf { it > 0L } ?: item.size,
            durationMs = item.durationMs,
            width = item.width,
            height = item.height,
            bucket = album,
            deletedAtSec = 0L
        )
        indexLegacyFile(context, target, entry, oldUri = item.uri, oldPath = source.absolutePath)
    }
    failed
}

/** Renames a live item on disk and reindexes it. */
fun legacyRenameItem(context: Context, item: MediaItem, newName: String): Boolean = synchronized(legacyTrashLock) {
    val rawPath = item.filePath.ifBlank { item.path }
    val source = if (rawPath.startsWith('/')) File(rawPath) else File(Environment.getExternalStorageDirectory(), rawPath)
    if (!source.exists() || !source.isFile) return false
    if (newName == source.name) return true
    val target = File(source.parentFile ?: return false, newName)
    if (target.exists()) return false
    if (!moveLegacyFile(source, target)) return false
    val entry = LegacyTrashEntry(
        id = item.id,
        trashName = target.name,
        originalPath = target.absolutePath,
        displayName = target.name,
        mime = item.mime,
        isVideo = item.isVideo,
        dateTakenMs = item.dateMillis,
        size = target.length().takeIf { it > 0L } ?: item.size,
        durationMs = item.durationMs,
        width = item.width,
        height = item.height,
        bucket = item.bucket,
        deletedAtSec = 0L
    )
    indexLegacyFile(context, target, entry, oldUri = item.uri, oldPath = source.absolutePath)
    true
}

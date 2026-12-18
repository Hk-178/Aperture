package com.aperture.gallery

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale

data class VaultEntry(
    val vaultName: String,
    val originalDisplayName: String,
    val originalRelativePath: String,
    val originalVolume: String,
    val mimeType: String,
    val isVideo: Boolean,
    val sizeBytes: Long,
    val dateAddedSec: Long,
    val dateTakenMs: Long,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val bucket: String
)

private fun vaultDir(context: Context): File = File(context.filesDir, "private_vault").apply { mkdirs() }
private fun vaultIndexFile(context: Context): File = File(vaultDir(context), "index.json")

private fun readVaultIndex(context: Context): MutableList<VaultEntry> {
    val file = vaultIndexFile(context)
    if (!file.exists()) return mutableListOf()
    return runCatching {
        val arr = JSONArray(file.readText())
        MutableList(arr.length()) { i -> arr.getJSONObject(i).toVaultEntry() }
    }.getOrDefault(mutableListOf())
}

private fun writeVaultIndex(context: Context, entries: List<VaultEntry>) {
    val arr = JSONArray()
    entries.forEach { arr.put(it.toJson()) }
    vaultIndexFile(context).writeText(arr.toString())
}

private fun JSONObject.toVaultEntry() = VaultEntry(
    vaultName = optString("vaultName"),
    originalDisplayName = optString("originalDisplayName"),
    originalRelativePath = optString("originalRelativePath"),
    originalVolume = optString("originalVolume", "external"),
    mimeType = optString("mimeType"),
    isVideo = optBoolean("isVideo"),
    sizeBytes = optLong("sizeBytes"),
    dateAddedSec = optLong("dateAddedSec"),
    dateTakenMs = optLong("dateTakenMs"),
    durationMs = optLong("durationMs"),
    width = optInt("width"),
    height = optInt("height"),
    bucket = optString("bucket")
)

private fun VaultEntry.toJson() = JSONObject().apply {
    put("vaultName", vaultName)
    put("originalDisplayName", originalDisplayName)
    put("originalRelativePath", originalRelativePath)
    put("originalVolume", originalVolume)
    put("mimeType", mimeType)
    put("isVideo", isVideo)
    put("sizeBytes", sizeBytes)
    put("dateAddedSec", dateAddedSec)
    put("dateTakenMs", dateTakenMs)
    put("durationMs", durationMs)
    put("width", width)
    put("height", height)
    put("bucket", bucket)
}

private fun vaultFile(context: Context, vaultName: String): File = File(vaultDir(context), vaultName)

fun queryPrivateVault(context: Context): List<MediaItem> {
    val entries = readVaultIndex(context)
    val kept = mutableListOf<VaultEntry>()
    val items = ArrayList<MediaItem>(entries.size)
    for (e in entries) {
        val f = vaultFile(context, e.vaultName)
        if (!f.exists()) continue
        kept += e
        val uri = Uri.fromFile(f)
        items += MediaItem(
            id = ("vault:${e.vaultName}").hashCode().toLong(),
            uri = uri,
            name = e.originalDisplayName,
            mime = e.mimeType,
            isVideo = e.isVideo,
            dateMillis = e.dateTakenMs,
            durationMs = e.durationMs,
            width = e.width,
            height = e.height,
            size = e.sizeBytes,
            bucket = e.bucket,
            path = e.originalRelativePath,
            isFavourite = false,
            volumeName = "vault",
            vaultEntry = e
        )
    }
    if (kept.size != entries.size) runCatching { writeVaultIndex(context, kept) }
    return items.sortedByDescending { it.dateMillis }
}

fun moveToPrivateVault(context: Context, items: List<MediaItem>): Int {
    val resolver = context.contentResolver
    val index = readVaultIndex(context)
    var moved = 0
    for (item in items) {
        if (item.vaultEntry != null) continue
        try {
            val ext = item.name.substringAfterLast('.', "").takeIf { it.isNotBlank() }?.let { ".$it" } ?: ""
            val vaultName = "pv_${item.id}_${System.currentTimeMillis()}$ext"
            val dest = vaultFile(context, vaultName)
            val input = resolver.openInputStream(item.uri) ?: continue
            input.use { ins -> dest.outputStream().use { outs -> ins.copyTo(outs) } }
            if (!dest.exists() || dest.length() <= 0L) { dest.delete(); continue }

            val entry = VaultEntry(
                vaultName = vaultName,
                originalDisplayName = item.name,
                originalRelativePath = item.path,
                originalVolume = item.volumeName,
                mimeType = item.mime,
                isVideo = item.isVideo,
                sizeBytes = item.size,
                dateAddedSec = 0L,
                dateTakenMs = item.dateMillis,
                durationMs = item.durationMs,
                width = item.width,
                height = item.height,
                bucket = item.bucket
            )
            index.add(0, entry)
            writeVaultIndex(context, index)

            // Remove original from MediaStore/public storage.
            runCatching { resolver.delete(item.uri, null, null) }
            moved++
        } catch (_: Exception) {
        }
    }
    return moved
}

fun restoreFromPrivateVault(context: Context, items: List<MediaItem>): Int {
    val resolver = context.contentResolver
    val index = readVaultIndex(context)
    var restored = 0
    for (item in items) {
        val entry = item.vaultEntry ?: continue
        val src = vaultFile(context, entry.vaultName)
        if (!src.exists()) continue
        try {
            val mime = entry.mimeType.ifBlank { if (entry.isVideo) "video/mp4" else "image/jpeg" }
            val rel = entry.originalRelativePath.ifBlank { if (entry.isVideo) Environment.DIRECTORY_MOVIES + "/Aperture/" else Environment.DIRECTORY_PICTURES + "/Aperture/" }
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, entry.originalDisplayName)
                put(MediaStore.MediaColumns.MIME_TYPE, mime)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.MediaColumns.RELATIVE_PATH, rel)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                } else {
                    val base = if (entry.isVideo) Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
                    else Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
                    val dir = File(base, "Aperture").apply { mkdirs() }
                    @Suppress("DEPRECATION")
                    put(MediaStore.MediaColumns.DATA, File(dir, entry.originalDisplayName).absolutePath)
                }
                if (entry.dateTakenMs > 0L) put(MediaStore.Images.Media.DATE_TAKEN, entry.dateTakenMs)
            }
            val collection = if (entry.isVideo) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            val destUri = resolver.insert(collection, values) ?: continue
            val ok = resolver.openOutputStream(destUri)?.use { out -> src.inputStream().use { ins -> ins.copyTo(out) } } != null
            if (!ok) {
                runCatching { resolver.delete(destUri, null, null) }
                continue
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val done = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
                runCatching { resolver.update(destUri, done, null, null) }
            }
            index.removeAll { it.vaultName == entry.vaultName }
            writeVaultIndex(context, index)
            runCatching { src.delete() }
            restored++
        } catch (_: Exception) {
        }
    }
    runCatching { MediaScannerConnection.scanFile(context, arrayOf(Environment.getExternalStorageDirectory().absolutePath), null, null) }
    return restored
}

fun deleteFromPrivateVault(context: Context, items: List<MediaItem>): Int {
    val index = readVaultIndex(context)
    var deleted = 0
    for (item in items) {
        val entry = item.vaultEntry ?: continue
        val src = vaultFile(context, entry.vaultName)
        runCatching { if (src.exists()) src.delete() }
        index.removeAll { it.vaultName == entry.vaultName }
        deleted++
    }
    writeVaultIndex(context, index)
    return deleted
}

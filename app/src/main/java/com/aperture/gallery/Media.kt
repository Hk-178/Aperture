package com.aperture.gallery

import android.Manifest
import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

const val THUMB_PX = 240

/** Shared Coil memory cache key so the grid thumbnail and the viewer handoff use one bitmap. */
fun mediaMemoryKey(item: MediaItem): String = "aperture-media-${item.id}"

const val ALBUM_RECENT = "sys:recent"
const val ALBUM_CAMERA = "sys:camera"
const val ALBUM_VIDEOS = "sys:videos"
const val ALBUM_SCREENSHOTS = "sys:screenshots"
const val ALBUM_FAVOURITES = "sys:favourites"
const val ALBUM_PRIVATE = "sys:private"
const val BUCKET_PREFIX = "bucket:"
const val EMPTY_PREFIX = "empty:"

const val SECTION_MORE_ALBUMS = "more_albums"
const val SECTION_MEDIA_TYPE = "media_type"
const val SECTION_MORE = "more"

private const val PREFS = "aperture_prefs"
private const val KEY_SORT_BOTTOM = "sort_at_bottom"
private const val KEY_AUTOPLAY = "autoplay_muted"
private const val KEY_PRIVATE_ALBUM = "show_private_album"
private const val KEY_IMMERSIVE = "view_immersive"
private const val KEY_COLUMNS = "grid_columns"
private const val KEY_HIDDEN = "hidden_items"
private const val KEY_FAVOURITES = "local_favourites"
private const val KEY_EDITED = "local_edited"
private const val KEY_ERASE_EXIF = "erase_exif_on_share"
private const val KEY_COMPAT_SHARE = "compat_share"
private const val KEY_EDIT_SAVING = "edit_saving"
private const val KEY_EMPTY_ALBUMS = "empty_albums"
private const val KEY_PINNED_ORDER = "pinned_order"
private const val KEY_MORE_ORDER = "more_order"
private const val KEY_SECTION_ORDER = "section_order"
private const val KEY_SECTION_HIDDEN = "section_hidden"

private val SYSTEM_BUCKETS = setOf(
    "camera", "screenshots", "screenshot", "screen recordings", "screen recordings",
    "screenrecordings", "screen records", "videos", "movies", "download", "downloads",
    "dcim", "recent", "favourites", "favorites", "private"
)

enum class MediaFilter(val label: String) {
    ALL("All"),
    PHOTO("Photo"),
    VIDEOS("Videos"),
    MOTION("Motion Photo"),
    SCREENSHOTS("Screenshots & screen recordings"),
    FAVOURITES("Favourites"),
    EDITED("Edited"),
    HIDE_CUSTOM_ALBUMS("Hide custom albums")
}

enum class EditSaving(val label: String) {
    ASK("Always ask"),
    COPY("Save as copy"),
    REPLACE("Replace original")
}

enum class QuickType(val label: String, val icon: Int) {
    MOTION_PHOTO("Motion Photo", Icons.motionPhoto),
    GIF("GIF", Icons.gif),
    PANORAMA("Panorama", Icons.panorama),
    SCREEN_RECORDINGS("Screen recordings", Icons.screenRecord),
    HDR("Dolby Vision/HDR", Icons.hdr)
}

data class MediaItem(
    val id: Long,
    val uri: Uri,
    val name: String,
    val mime: String,
    val isVideo: Boolean,
    val dateMillis: Long,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val size: Long,
    val bucket: String,
    val path: String,
    val isFavourite: Boolean,
    val isMotionPhoto: Boolean,
    val volumeName: String = "external",
    val dateExpiresSec: Long = 0L
) {
    val searchKey: String = "$name $bucket".lowercase(Locale.ROOT)

    val isScreenshot: Boolean = run {
        val hay = "$bucket $name $path".lowercase(Locale.ROOT)
        "screenshot" in hay || "screen record" in hay || "screen_record" in hay ||
            "screenrecord" in hay || "screen shot" in hay
    }

    val isCustomAlbum: Boolean =
        bucket.isNotBlank() && bucket.lowercase(Locale.ROOT) !in SYSTEM_BUCKETS

    private val hay: String = "$name $bucket $mime $path".lowercase(Locale.ROOT)

    val isGif: Boolean = mime.equals("image/gif", ignoreCase = true) || name.endsWith(".gif", ignoreCase = true)

    val isHeicAvif: Boolean =
        mime.contains("heic", true) || mime.contains("heif", true) || mime.contains("avif", true) ||
            name.endsWith(".heic", true) || name.endsWith(".heif", true) || name.endsWith(".avif", true)

    val isHdr: Boolean = "hdr" in hay || "dolby" in hay || "hlg" in hay

    val isPanorama: Boolean = !isVideo && (
        "pano" in hay || (width > 0 && height > 0 && width.toFloat() / height >= 2.4f)
    )

    val isScreenRecording: Boolean = isVideo && (
        "screen record" in hay || "screen_record" in hay || "screenrecord" in hay || "screen rec" in hay
    )

    val isShortVideo: Boolean = isVideo && durationMs in 1..5000

    val isCompatibleCandidate: Boolean = isHeicAvif || isHdr

    val isContactAvatarSource: Boolean = !isVideo
}

data class Album(
    val key: String,
    val name: String,
    val items: List<MediaItem>
) {
    val cover: MediaItem? get() = items.lastOrNull()
    val isEmptyAlbum: Boolean get() = key.startsWith(EMPTY_PREFIX)
}

data class AlbumsResult(
    val pinned: List<Album>,
    val more: List<Album>,
    val all: List<Album>,
    val defaultPinnedKeys: List<String>
)

class GalleryState(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private var refreshJob: Job? = null
    private var searchJob: Job? = null
    private var refreshPaused = false
    private var pendingRefresh = false

    var items by mutableStateOf<List<MediaItem>>(emptyList())
        private set
    var loadedOnce by mutableStateOf(false)
        private set
    var loading by mutableStateOf(true)
        private set
    var refreshTick by mutableIntStateOf(0)
        private set

    var sortAtBottom by mutableStateOf(prefs.getBoolean(KEY_SORT_BOTTOM, true))
        private set
    var autoplayMuted by mutableStateOf(prefs.getBoolean(KEY_AUTOPLAY, true))
        private set
    var showPrivateAlbum by mutableStateOf(prefs.getBoolean(KEY_PRIVATE_ALBUM, false))
        private set
    var immersive by mutableStateOf(prefs.getBoolean(KEY_IMMERSIVE, false))
        private set
    var columns by mutableIntStateOf(prefs.getInt(KEY_COLUMNS, 4).coerceIn(2, 6))
        private set

    var hiddenIds by mutableStateOf(readLongSet(prefs, KEY_HIDDEN))
        private set
    var localFavourites by mutableStateOf(readLongSet(prefs, KEY_FAVOURITES))
        private set
    var localEdited by mutableStateOf(readLongSet(prefs, KEY_EDITED))
        private set
    var eraseExifOnShare by mutableStateOf(prefs.getBoolean(KEY_ERASE_EXIF, false))
        private set
    var compatShare by mutableStateOf(prefs.getBoolean(KEY_COMPAT_SHARE, false))
        private set
    var editSaving by mutableStateOf(
        EditSaving.entries.firstOrNull { it.name == prefs.getString(KEY_EDIT_SAVING, null) } ?: EditSaving.ASK
    )
        private set
    var emptyAlbums by mutableStateOf(prefs.getStringSet(KEY_EMPTY_ALBUMS, emptySet()).orEmpty().toSet())
        private set
    var pinnedOrder by mutableStateOf(readList(prefs, KEY_PINNED_ORDER))
        private set
    var moreOrder by mutableStateOf(prefs.getString(KEY_MORE_ORDER, "").orEmpty().split('\n').filter { it.isNotBlank() })
        private set
    var sectionOrder by mutableStateOf(
        prefs.getString(KEY_SECTION_ORDER, null)?.split('\n')?.filter { it.isNotBlank() }
            ?: listOf(SECTION_MORE_ALBUMS, SECTION_MEDIA_TYPE, SECTION_MORE)
    )
        private set
    var sectionHidden by mutableStateOf(prefs.getStringSet(KEY_SECTION_HIDDEN, emptySet()).orEmpty().toSet())
        private set
    var trashed by mutableStateOf<List<MediaItem>>(emptyList())
        private set
    var quickType by mutableStateOf<QuickType?>(null)

    var searchResults by mutableStateOf<List<MediaItem>?>(null)
        private set
    private var searchQuery by mutableStateOf("")

    var filter by mutableStateOf(MediaFilter.ALL)
    var query: String
        get() = searchQuery
        set(value) {
            if (value != searchQuery) {
                searchQuery = value
                scheduleSearch(value)
            }
        }
    var searchOpen by mutableStateOf(false)
    var selecting by mutableStateOf(false)
    var selectedIds by mutableStateOf<Set<Long>>(emptySet())

    private fun scheduleSearch(raw: String) {
        searchJob?.cancel()
        val q = raw.trim()
        if (q.isEmpty()) {
            searchResults = null
            return
        }
        searchJob = scope.launch {
            delay(250)
            val found = withContext(Dispatchers.IO) {
                runCatching { querySearch(context, q, localFavourites) }.getOrDefault(emptyList())
            }
            if (searchQuery.trim() == q) searchResults = found
        }
    }

    fun refresh() {
        if (refreshPaused) {
            pendingRefresh = true
            return
        }
        refreshJob?.cancel()
        refreshJob = scope.launch {
            val loaded = withContext(Dispatchers.IO) {
                val list = runCatching { queryMedia(context, localFavourites) }.getOrDefault(emptyList())
                val trash = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    runCatching { queryTrashed(context) }.getOrDefault(emptyList())
                } else emptyList()
                list to trash
            }
            items = loaded.first
            trashed = loaded.second
            loadedOnce = true
            loading = false
            refreshTick++
            if (searchQuery.isNotBlank()) scheduleSearch(searchQuery)
        }
    }

    /**
     * Pause MediaStore refreshes while the viewer is open so a changing library does not
     * rebuild the grid and viewer list mid-transition. Any skipped refresh runs once on resume.
     */
    fun setRefreshPaused(paused: Boolean) {
        if (refreshPaused == paused) return
        refreshPaused = paused
        if (paused) {
            // A scan already in flight must not replace the list while the viewer is open.
            if (refreshJob?.isActive == true) {
                refreshJob?.cancel()
                pendingRefresh = true
            }
        } else if (pendingRefresh) {
            pendingRefresh = false
            refresh()
        }
    }

    fun updateSortAtBottom(value: Boolean) {
        sortAtBottom = value
        prefs.edit().putBoolean(KEY_SORT_BOTTOM, value).apply()
    }

    fun updateAutoplayMuted(value: Boolean) {
        autoplayMuted = value
        prefs.edit().putBoolean(KEY_AUTOPLAY, value).apply()
    }

    fun updateShowPrivateAlbum(value: Boolean) {
        showPrivateAlbum = value
        prefs.edit().putBoolean(KEY_PRIVATE_ALBUM, value).apply()
    }

    fun updateImmersive(value: Boolean) {
        immersive = value
        prefs.edit().putBoolean(KEY_IMMERSIVE, value).apply()
    }

    fun updateColumns(value: Int) {
        val safe = value.coerceIn(2, 6)
        if (safe == columns) return
        columns = safe
        prefs.edit().putInt(KEY_COLUMNS, safe).apply()
    }

    fun updateEraseExifOnShare(value: Boolean) {
        eraseExifOnShare = value
        prefs.edit().putBoolean(KEY_ERASE_EXIF, value).apply()
    }

    fun updateCompatShare(value: Boolean) {
        compatShare = value
        prefs.edit().putBoolean(KEY_COMPAT_SHARE, value).apply()
    }

    fun updateEditSaving(value: EditSaving) {
        editSaving = value
        prefs.edit().putString(KEY_EDIT_SAVING, value.name).apply()
    }

    fun addEmptyAlbum(rawName: String): Boolean {
        val name = cleanAlbumName(rawName)
        if (name.isEmpty()) return false
        if (name in emptyAlbums) return false
        if (items.any { it.isCustomAlbum && it.bucket.equals(name, ignoreCase = true) }) return false
        emptyAlbums = emptyAlbums + name
        prefs.edit().putStringSet(KEY_EMPTY_ALBUMS, emptyAlbums.toSet()).apply()
        return true
    }

    fun removeEmptyAlbum(name: String) {
        if (name !in emptyAlbums) return
        emptyAlbums = emptyAlbums - name
        prefs.edit().putStringSet(KEY_EMPTY_ALBUMS, emptyAlbums.toSet()).apply()
    }

    fun albumNameExists(rawName: String): Boolean {
        val name = cleanAlbumName(rawName)
        if (name.isEmpty()) return true
        if (name in emptyAlbums) return true
        return items.any { it.isCustomAlbum && it.bucket.equals(name, ignoreCase = true) }
    }

    fun savePinnedOrder(order: List<String>) {
        pinnedOrder = order
        prefs.edit().putString(KEY_PINNED_ORDER, order.joinToString("\n")).apply()
    }

    fun saveMoreOrder(order: List<String>) {
        moreOrder = order
        prefs.edit().putString(KEY_MORE_ORDER, order.joinToString("\n")).apply()
    }

    fun togglePinned(key: String, pinned: Boolean, defaultOrder: List<String>) {
        val current = pinnedOrder ?: defaultOrder
        val next = if (pinned) {
            if (key in current) current else current + key
        } else current.filterNot { it == key }
        savePinnedOrder(next)
    }

    fun saveSectionOrder(order: List<String>) {
        sectionOrder = order
        prefs.edit().putString(KEY_SECTION_ORDER, order.joinToString("\n")).apply()
    }

    fun saveSectionHidden(hidden: Set<String>) {
        sectionHidden = hidden
        prefs.edit().putStringSet(KEY_SECTION_HIDDEN, hidden.toSet()).apply()
    }

    fun toggleFavourite(item: MediaItem) {
        val target = !item.isFavourite
        localFavourites = if (target) localFavourites + item.id else localFavourites - item.id
        writeLongSet(prefs, KEY_FAVOURITES, localFavourites)
        items = items.map { if (it.id == item.id) it.copy(isFavourite = target) else it }
        scope.launch(Dispatchers.IO) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_FAVORITE, if (target) 1 else 0)
                }
                runCatching { context.contentResolver.update(item.uri, values, null, null) }
            }
        }
    }

    fun hide(id: Long) {
        if (id in hiddenIds) return
        hiddenIds = hiddenIds + id
        writeLongSet(prefs, KEY_HIDDEN, hiddenIds)
    }

    fun unhide(id: Long) {
        if (id !in hiddenIds) return
        hiddenIds = hiddenIds - id
        writeLongSet(prefs, KEY_HIDDEN, hiddenIds)
    }

    fun markEdited(id: Long) {
        if (id in localEdited) return
        localEdited = localEdited + id
        writeLongSet(prefs, KEY_EDITED, localEdited)
    }

    fun openSearch() {
        if (!searchOpen) {
            searchOpen = true
            query = ""
        }
    }

    fun closeSearch() {
        searchOpen = false
        query = ""
        selectedIds = emptySet()
    }

    fun startSelecting(initialId: Long? = null) {
        selecting = true
        selectedIds = if (initialId != null) setOf(initialId) else emptySet()
        closeSearchKeepSelection()
    }

    private fun closeSearchKeepSelection() {
        searchOpen = false
        query = ""
    }

    fun toggleSelected(id: Long) {
        selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
    }

    fun clearSelection() {
        selecting = false
        selectedIds = emptySet()
    }

    /** Removes deleted items from the visible grids immediately so layout can animate. */
    fun removeItemsLocally(ids: Set<Long>) {
        if (ids.isEmpty()) return
        refreshJob?.cancel()
        searchJob?.cancel()
        items = items.filter { it.id !in ids }
        searchResults = searchResults?.filter { it.id !in ids }
        selectedIds = selectedIds - ids
    }
}

private fun readLongSet(prefs: android.content.SharedPreferences, key: String): Set<Long> =
    prefs.getStringSet(key, emptySet()).orEmpty().mapNotNull { it.toLongOrNull() }.toSet()

private fun writeLongSet(prefs: android.content.SharedPreferences, key: String, value: Set<Long>) {
    prefs.edit().putStringSet(key, value.map { it.toString() }.toSet()).apply()
}

private fun readList(prefs: android.content.SharedPreferences, key: String): List<String>? =
    prefs.getString(key, null)?.split('\n')?.filter { it.isNotBlank() }

fun externalVolumes(context: Context): List<String> {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return listOf("external")
    return runCatching {
        MediaStore.getExternalVolumeNames(context).toList().ifEmpty { listOf("external") }
    }.getOrDefault(listOf("external"))
}

private fun queryMedia(context: Context, localFavourites: Set<Long>): List<MediaItem> {
    val selection = buildString {
        append(MediaStore.Files.FileColumns.MEDIA_TYPE).append(" IN (?, ?)")
        append(" AND ").append(MediaStore.MediaColumns.SIZE).append(" > 0")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            append(" AND ").append(MediaStore.MediaColumns.IS_PENDING).append(" = 0")
        }
    }
    val args = arrayOf(
        MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE.toString(),
        MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO.toString()
    )
    val result = ArrayList<MediaItem>()
    for (volume in externalVolumes(context)) {
        result += readMediaCursor(
            context,
            MediaStore.Files.getContentUri(volume),
            selection,
            args,
            localFavourites,
            volume
        )
    }
    return result.sortedWith(compareBy<MediaItem> { it.dateMillis }.thenBy { it.id })
}

private fun readMediaCursor(
    context: Context,
    collection: Uri,
    selection: String,
    args: Array<String>,
    localFavourites: Set<Long>,
    volumeName: String = "external"
): List<MediaItem> {
    val projection = mutableListOf(
        MediaStore.MediaColumns._ID,
        MediaStore.MediaColumns.DISPLAY_NAME,
        MediaStore.MediaColumns.MIME_TYPE,
        MediaStore.MediaColumns.DATE_ADDED,
        MediaStore.MediaColumns.SIZE,
        MediaStore.MediaColumns.WIDTH,
        MediaStore.MediaColumns.HEIGHT,
        MediaStore.MediaColumns.BUCKET_DISPLAY_NAME,
        MediaStore.Files.FileColumns.MEDIA_TYPE,
        MediaStore.Video.VideoColumns.DURATION
    )
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        projection += MediaStore.MediaColumns.RELATIVE_PATH
    } else {
        @Suppress("DEPRECATION")
        projection += MediaStore.MediaColumns.DATA
    }
    val hasStoreFavourite = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
    if (hasStoreFavourite) projection += MediaStore.MediaColumns.IS_FAVORITE
    if (Build.VERSION.SDK_INT >= 37) projection += MediaStore.Files.FileColumns.SPECIAL_FORMAT

    val result = ArrayList<MediaItem>()
    val sortOrder = "${MediaStore.MediaColumns.DATE_ADDED} ASC, ${MediaStore.MediaColumns._ID} ASC"
    val cursor = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        val queryArgs = Bundle().apply {
            putString(ContentResolver.QUERY_ARG_SQL_SELECTION, selection)
            putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, args)
            putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_EXCLUDE)
            putStringArray(
                ContentResolver.QUERY_ARG_SORT_COLUMNS,
                arrayOf(MediaStore.MediaColumns.DATE_ADDED, MediaStore.MediaColumns._ID)
            )
            putInt(ContentResolver.QUERY_ARG_SORT_DIRECTION, ContentResolver.QUERY_SORT_DIRECTION_ASCENDING)
        }
        context.contentResolver.query(collection, projection.toTypedArray(), queryArgs, null)
    } else {
        context.contentResolver.query(collection, projection.toTypedArray(), selection, args, sortOrder)
    } ?: return emptyList()

    cursor.use { c ->
        val idIdx = c.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
        val nameIdx = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
        val mimeIdx = c.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
        val dateIdx = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED)
        val sizeIdx = c.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
        val widthIdx = c.getColumnIndex(MediaStore.MediaColumns.WIDTH)
        val heightIdx = c.getColumnIndex(MediaStore.MediaColumns.HEIGHT)
        val bucketIdx = c.getColumnIndex(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME)
        val typeIdx = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MEDIA_TYPE)
        val durationIdx = c.getColumnIndex(MediaStore.Video.VideoColumns.DURATION)
        val relativeIdx = c.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
        @Suppress("DEPRECATION")
        val dataIdx = c.getColumnIndex(MediaStore.MediaColumns.DATA)
        val favIdx = if (hasStoreFavourite) c.getColumnIndex(MediaStore.MediaColumns.IS_FAVORITE) else -1
        val specialIdx = if (Build.VERSION.SDK_INT >= 37) c.getColumnIndex(MediaStore.Files.FileColumns.SPECIAL_FORMAT) else -1

        while (c.moveToNext()) {
            val id = c.getLong(idIdx)
            val isVideo = c.getInt(typeIdx) == MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO
            val name = c.getString(nameIdx) ?: "Untitled"
            val mime = c.getString(mimeIdx) ?: if (isVideo) "video/*" else "image/*"
            val path = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                (if (relativeIdx >= 0) c.getString(relativeIdx).orEmpty() else "") + name
            } else {
                if (dataIdx >= 0) c.getString(dataIdx).orEmpty() else name
            }
            val bucketFromPath = path.substringBeforeLast('/', "").substringAfterLast('/')
            val bucket = (if (bucketIdx >= 0) c.getString(bucketIdx) else null)?.takeIf { it.isNotBlank() }
                ?: bucketFromPath.ifBlank { "Other" }
            val isFav = id in localFavourites || (favIdx >= 0 && c.getInt(favIdx) == 1)
            val lowerName = name.lowercase(Locale.ROOT)
            val lowerBucket = bucket.lowercase(Locale.ROOT)
            val specialMotion = specialIdx >= 0 &&
                c.getInt(specialIdx) == MediaStore.Files.FileColumns.SPECIAL_FORMAT_MOTION_PHOTO
            val motion = !isVideo && (specialMotion ||
                lowerName.startsWith("mvimg") || "motion" in lowerName || "motion" in lowerBucket ||
                    "microvideo" in lowerName)
            val uri = ContentUris.withAppendedId(MediaStore.Files.getContentUri(volumeName), id)
            result += MediaItem(
                id = id,
                uri = uri,
                name = name,
                mime = mime,
                isVideo = isVideo,
                dateMillis = c.getLong(dateIdx) * 1000L,
                durationMs = if (durationIdx >= 0 && isVideo) c.getLong(durationIdx).coerceAtLeast(0L) else 0L,
                width = if (widthIdx >= 0) c.getInt(widthIdx) else 0,
                height = if (heightIdx >= 0) c.getInt(heightIdx) else 0,
                size = if (sizeIdx >= 0) c.getLong(sizeIdx) else 0L,
                bucket = bucket,
                path = path,
                isFavourite = isFav,
                isMotionPhoto = motion,
                volumeName = volumeName
            )
        }
    }
    return result.sortedWith(compareBy<MediaItem> { it.dateMillis }.thenBy { it.id })
}

private val MONTH_NAMES = mapOf(
    "january" to 1, "jan" to 1, "february" to 2, "feb" to 2, "march" to 3, "mar" to 3,
    "april" to 4, "apr" to 4, "may" to 5, "june" to 6, "jun" to 6, "july" to 7, "jul" to 7,
    "august" to 8, "aug" to 8, "september" to 9, "sep" to 9, "sept" to 9,
    "october" to 10, "oct" to 10, "november" to 11, "nov" to 11, "december" to 12, "dec" to 12
)

private fun escapeLike(raw: String): String =
    raw.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")

/** Query MediaStore for name/album names, plus year and month names via DATE_TAKEN ranges. */
private fun querySearch(context: Context, rawQuery: String, localFavourites: Set<Long>): List<MediaItem> {
    val q = rawQuery.trim()
    val pattern = "%${escapeLike(q)}%"
    val clauses = ArrayList<String>()
    val args = ArrayList<String>()

    clauses += "(${MediaStore.MediaColumns.DISPLAY_NAME} LIKE ? ESCAPE '\\' OR " +
        "${MediaStore.MediaColumns.BUCKET_DISPLAY_NAME} LIKE ? ESCAPE '\\')"
    args += pattern
    args += pattern

    val lower = q.lowercase(Locale.ROOT)
    val year = Regex("\\b(19|20)\\d{2}\\b").find(lower)?.value?.toIntOrNull()
    val month = MONTH_NAMES.entries
        .filter { Regex("\\b${it.key}\\b").containsMatchIn(lower) }
        .maxByOrNull { it.key.length }?.value
    val zone = ZoneId.systemDefault()
    if (month != null && year != null) {
        val start = LocalDate.of(year, month, 1).atStartOfDay(zone).toInstant().toEpochMilli()
        val end = LocalDate.of(year, month, 1).plusMonths(1).atStartOfDay(zone).toInstant().toEpochMilli()
        clauses += "(${MediaStore.Images.ImageColumns.DATE_TAKEN} >= ? AND ${MediaStore.Images.ImageColumns.DATE_TAKEN} < ?)"
        args += start.toString()
        args += end.toString()
    } else if (year != null) {
        val start = LocalDate.of(year, 1, 1).atStartOfDay(zone).toInstant().toEpochMilli()
        val end = LocalDate.of(year + 1, 1, 1).atStartOfDay(zone).toInstant().toEpochMilli()
        clauses += "(${MediaStore.Images.ImageColumns.DATE_TAKEN} >= ? AND ${MediaStore.Images.ImageColumns.DATE_TAKEN} < ?)"
        args += start.toString()
        args += end.toString()
    } else if (month != null) {
        val currentYear = LocalDate.now().year
        val ors = ArrayList<String>()
        for (y in 2000..currentYear) {
            val start = LocalDate.of(y, month, 1).atStartOfDay(zone).toInstant().toEpochMilli()
            val end = LocalDate.of(y, month, 1).plusMonths(1).atStartOfDay(zone).toInstant().toEpochMilli()
            ors += "(${MediaStore.Images.ImageColumns.DATE_TAKEN} >= ? AND ${MediaStore.Images.ImageColumns.DATE_TAKEN} < ?)"
            args += start.toString()
            args += end.toString()
        }
        clauses += "(${ors.joinToString(" OR ")})"
    }

    val selection = buildString {
        append(MediaStore.Files.FileColumns.MEDIA_TYPE).append(" IN (?, ?)")
        append(" AND ").append(MediaStore.MediaColumns.SIZE).append(" > 0")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            append(" AND ").append(MediaStore.MediaColumns.IS_PENDING).append(" = 0")
        }
        append(" AND (").append(clauses.joinToString(" OR ")).append(")")
    }
    val fullArgs = (listOf(
        MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE.toString(),
        MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO.toString()
    ) + args).toTypedArray()
    val result = ArrayList<MediaItem>()
    for (volume in externalVolumes(context)) {
        result += readMediaCursor(
            context,
            MediaStore.Files.getContentUri(volume),
            selection,
            fullArgs,
            localFavourites,
            volume
        )
    }
    return result.sortedWith(compareBy<MediaItem> { it.dateMillis }.thenBy { it.id })
}

private fun queryTrashed(context: Context): List<MediaItem> {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return emptyList()
    val projection = arrayOf(
        MediaStore.MediaColumns._ID,
        MediaStore.MediaColumns.DISPLAY_NAME,
        MediaStore.MediaColumns.MIME_TYPE,
        MediaStore.Files.FileColumns.MEDIA_TYPE,
        MediaStore.MediaColumns.SIZE,
        MediaStore.MediaColumns.DATE_TAKEN,
        MediaStore.MediaColumns.DATE_MODIFIED,
        MediaStore.MediaColumns.IS_TRASHED,
        MediaStore.MediaColumns.DATE_EXPIRES,
        MediaStore.MediaColumns.RELATIVE_PATH,
        MediaStore.MediaColumns.VOLUME_NAME,
        MediaStore.MediaColumns.BUCKET_DISPLAY_NAME,
        MediaStore.MediaColumns.WIDTH,
        MediaStore.MediaColumns.HEIGHT,
        MediaStore.Video.VideoColumns.DURATION
    )
    val result = ArrayList<MediaItem>()
    for (volume in externalVolumes(context)) {
        val queryArgs = Bundle().apply {
            putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_ONLY)
            putString(ContentResolver.QUERY_ARG_SQL_SELECTION, "media_type IN (1,3)")
            putStringArray(
                ContentResolver.QUERY_ARG_SORT_COLUMNS,
                arrayOf(MediaStore.MediaColumns.DATE_EXPIRES, MediaStore.MediaColumns.DATE_MODIFIED)
            )
            putInt(ContentResolver.QUERY_ARG_SORT_DIRECTION, ContentResolver.QUERY_SORT_DIRECTION_DESCENDING)
        }
        val cursor = runCatching {
            context.contentResolver.query(
                MediaStore.Files.getContentUri(volume),
                projection,
                queryArgs,
                null
            )
        }.getOrNull() ?: continue
        cursor.use { c ->
            val idIdx = c.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
            val nameIdx = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
            val mimeIdx = c.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
            val typeIdx = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MEDIA_TYPE)
            val sizeIdx = c.getColumnIndex(MediaStore.MediaColumns.SIZE)
            val takenIdx = c.getColumnIndex(MediaStore.MediaColumns.DATE_TAKEN)
            val modifiedIdx = c.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
            val trashedIdx = c.getColumnIndex(MediaStore.MediaColumns.IS_TRASHED)
            val expiresIdx = c.getColumnIndex(MediaStore.MediaColumns.DATE_EXPIRES)
            val relativeIdx = c.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
            val volumeIdx = c.getColumnIndex(MediaStore.MediaColumns.VOLUME_NAME)
            val bucketIdx = c.getColumnIndex(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME)
            val widthIdx = c.getColumnIndex(MediaStore.MediaColumns.WIDTH)
            val heightIdx = c.getColumnIndex(MediaStore.MediaColumns.HEIGHT)
            val durationIdx = c.getColumnIndex(MediaStore.Video.VideoColumns.DURATION)
            while (c.moveToNext()) {
                if (trashedIdx < 0 || c.getInt(trashedIdx) != 1) continue
                val id = c.getLong(idIdx)
                val isVideo = c.getInt(typeIdx) == MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO
                val name = c.getString(nameIdx) ?: "Untitled"
                val mime = c.getString(mimeIdx) ?: if (isVideo) "video/*" else "image/*"
                val relative = if (relativeIdx >= 0) c.getString(relativeIdx).orEmpty() else ""
                val rawPath = relative + name
                val bucketFromPath = rawPath.substringBeforeLast('/', "").substringAfterLast('/')
                val bucket = (if (bucketIdx >= 0) c.getString(bucketIdx) else null)
                    ?.takeIf { it.isNotBlank() } ?: bucketFromPath.ifBlank { "Other" }
                val actualVolume = (if (volumeIdx >= 0) c.getString(volumeIdx) else null)
                    ?.takeIf { it.isNotBlank() } ?: volume
                val uri = ContentUris.withAppendedId(MediaStore.Files.getContentUri(actualVolume), id)
                val takenSec = if (takenIdx >= 0) c.getLong(takenIdx) / 1000L else 0L
                val modifiedSec = if (modifiedIdx >= 0) c.getLong(modifiedIdx) else 0L
                result += MediaItem(
                    id = id,
                    uri = uri,
                    name = name,
                    mime = mime,
                    isVideo = isVideo,
                    dateMillis = (if (modifiedSec > 0) modifiedSec else takenSec) * 1000L,
                    durationMs = if (durationIdx >= 0 && isVideo) c.getLong(durationIdx).coerceAtLeast(0L) else 0L,
                    width = if (widthIdx >= 0) c.getInt(widthIdx) else 0,
                    height = if (heightIdx >= 0) c.getInt(heightIdx) else 0,
                    size = if (sizeIdx >= 0) c.getLong(sizeIdx) else 0L,
                    bucket = bucket,
                    path = rawPath,
                    isFavourite = false,
                    isMotionPhoto = false,
                    volumeName = actualVolume,
                    dateExpiresSec = if (expiresIdx >= 0) c.getLong(expiresIdx) else 0L
                )
            }
        }
    }
    return result.sortedByDescending { it.dateExpiresSec }
}

fun formatDaysLeft(item: MediaItem): String {
    val expiresMs = item.dateExpiresSec * 1000L
    if (expiresMs <= 0L) return "30 days left"
    val msLeft = expiresMs - System.currentTimeMillis()
    val days = kotlin.math.ceil(msLeft / 86_400_000.0).toInt().coerceAtLeast(0)
    return if (days == 1) "1 day left" else "$days days left"
}

fun requiredMediaPermissions(): Array<String> = when {
    Build.VERSION.SDK_INT >= 34 -> arrayOf(
        Manifest.permission.READ_MEDIA_IMAGES,
        Manifest.permission.READ_MEDIA_VIDEO,
        "android.permission.READ_MEDIA_VISUAL_USER_SELECTED"
    )
    Build.VERSION.SDK_INT >= 33 -> arrayOf(
        Manifest.permission.READ_MEDIA_IMAGES,
        Manifest.permission.READ_MEDIA_VIDEO
    )
    else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
}

fun hasAllFilesAccess(): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.R || runCatching { Environment.isExternalStorageManager() }.getOrDefault(false)

fun hasMediaPermission(context: Context): Boolean {
    val permissions = when {
        Build.VERSION.SDK_INT >= 34 -> listOf(
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VIDEO,
            "android.permission.READ_MEDIA_VISUAL_USER_SELECTED"
        )
        Build.VERSION.SDK_INT >= 33 -> listOf(
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VIDEO
        )
        else -> listOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }
    return permissions.any {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }
}

fun matchesFilter(item: MediaItem, filter: MediaFilter, editedIds: Set<Long>): Boolean = when (filter) {
    MediaFilter.ALL -> true
    MediaFilter.PHOTO -> !item.isVideo
    MediaFilter.VIDEOS -> item.isVideo
    MediaFilter.MOTION -> item.isMotionPhoto
    MediaFilter.SCREENSHOTS -> item.isScreenshot
    MediaFilter.FAVOURITES -> item.isFavourite
    MediaFilter.EDITED -> item.id in editedIds || item.looksEdited
    MediaFilter.HIDE_CUSTOM_ALBUMS -> !item.isCustomAlbum
}

private val MediaItem.looksEdited: Boolean
    get() {
        val hay = "$name $bucket".lowercase(Locale.ROOT)
        return "edited" in hay || "retouch" in hay || "enhance" in hay || "_edit" in hay
    }

private fun MediaItem.isCameraBucket(): Boolean =
    bucket.equals("Camera", ignoreCase = true) || path.contains("/DCIM/Camera/", ignoreCase = true)

fun resolveAlbumItems(
    allItems: List<MediaItem>,
    key: String,
    hiddenIds: Set<Long>,
    showPrivate: Boolean
): List<MediaItem> {
    if (key == ALBUM_PRIVATE) return allItems.filter { it.id in hiddenIds }
    if (key.startsWith(EMPTY_PREFIX)) return emptyList()
    val base = if (showPrivate) allItems else allItems.filter { it.id !in hiddenIds }
    return when (key) {
        ALBUM_RECENT -> base
        ALBUM_CAMERA -> base.filter { it.isCameraBucket() }
        ALBUM_VIDEOS -> base.filter { it.isVideo }
        ALBUM_SCREENSHOTS -> base.filter { it.isScreenshot }
        ALBUM_FAVOURITES -> base.filter { it.isFavourite }
        else -> if (key.startsWith(BUCKET_PREFIX)) {
            val bucket = key.removePrefix(BUCKET_PREFIX)
            base.filter { it.bucket == bucket }
        } else emptyList()
    }
}

fun albumTitle(key: String?): String = when {
    key == null -> "Photos"
    key == ALBUM_RECENT -> "Recent"
    key == ALBUM_CAMERA -> "Camera"
    key == ALBUM_VIDEOS -> "Videos"
    key == ALBUM_SCREENSHOTS -> "Screenshots"
    key == ALBUM_FAVOURITES -> "Favourites"
    key == ALBUM_PRIVATE -> "Private"
    key.startsWith(BUCKET_PREFIX) -> key.removePrefix(BUCKET_PREFIX)
    key.startsWith(EMPTY_PREFIX) -> key.removePrefix(EMPTY_PREFIX)
    else -> "Album"
}

fun albumIcon(key: String): Int = when (key) {
    ALBUM_FAVOURITES -> Icons.heart
    ALBUM_VIDEOS -> Icons.video
    ALBUM_PRIVATE -> Icons.lock
    ALBUM_RECENT, ALBUM_CAMERA, ALBUM_SCREENSHOTS -> Icons.photos
    else -> Icons.folder
}

private val APP_NAMES = listOf(
    "whatsapp", "instagram", "facebook", "messenger", "telegram", "snapchat", "twitter", "tiktok",
    "linkedin", "discord", "signal", "wechat", "viber", "pinterest", "reddit", "tumblr",
    "nextdoor", "threads", "bluesky", "sharechat", "truecaller", "zoom", "teams", "skype",
    "vsco", "snapseed", "lightroom", "canva", "picsart", "capcut", "inshot"
)

fun appNamedBucket(name: String): Boolean {
    val n = name.lowercase(Locale.ROOT)
    return APP_NAMES.any { it in n }
}

fun defaultPinnedKeys(items: List<MediaItem>, hiddenIds: Set<Long>, showPrivate: Boolean): List<String> {
    val base = if (showPrivate) items else items.filter { it.id !in hiddenIds }
    val counts = base.filter { it.isCustomAlbum }.groupBy { it.bucket }.mapValues { it.value.size }
    val top = counts.entries
        .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key.lowercase(Locale.ROOT) })
        .take(3)
        .map { BUCKET_PREFIX + it.key }
    return listOf(ALBUM_RECENT, ALBUM_VIDEOS, ALBUM_FAVOURITES) + top
}

fun buildAlbums(
    allItems: List<MediaItem>,
    hiddenIds: Set<Long>,
    showPrivate: Boolean,
    pinnedOrder: List<String>?,
    moreOrder: List<String> = emptyList(),
    emptyAlbums: Set<String> = emptySet()
): AlbumsResult {
    val base = if (showPrivate) allItems else allItems.filter { it.id !in hiddenIds }
    val customNames = base.filter { it.isCustomAlbum }
        .groupBy { it.bucket }
        .mapValues { it.value }
    val allCustomNames = (customNames.keys + emptyAlbums).distinct()
    val orderIndex = moreOrder.withIndex().associate { it.value to it.index }
    val sortedCustomNames = allCustomNames.sortedWith(
        compareBy<String> { orderIndex[it] ?: Int.MAX_VALUE }
            .thenBy { it.lowercase(Locale.ROOT) }
    )
    val customAlbums = sortedCustomNames.map { name ->
        Album(BUCKET_PREFIX + name, name, customNames[name].orEmpty().sortedBy { it.dateMillis })
    }
    val all = listOf(
        Album(ALBUM_RECENT, "Recent", base),
        Album(ALBUM_CAMERA, "Camera", base.filter { it.isCameraBucket() }),
        Album(ALBUM_VIDEOS, "Videos", base.filter { it.isVideo }),
        Album(ALBUM_SCREENSHOTS, "Screenshots", base.filter { it.isScreenshot }),
        Album(ALBUM_FAVOURITES, "Favourites", base.filter { it.isFavourite })
    ) + customAlbums
    val byKey = all.associateBy { it.key }
    val defaults = defaultPinnedKeys(allItems, hiddenIds, showPrivate)
    val resolvedPinnedKeys = (pinnedOrder ?: defaults).filter { it in byKey }
    val pinned = resolvedPinnedKeys.mapNotNull { byKey[it] }
    val pinnedSet = pinned.map { it.key }.toSet()
    val more = all.filter { it.key !in pinnedSet }.sortedWith(
        compareBy<Album> { orderIndex[it.key.removePrefix(BUCKET_PREFIX)] ?: (orderIndex[it.key] ?: Int.MAX_VALUE) }
            .thenBy { all.indexOf(it) }
    )
    return AlbumsResult(pinned, more, all, defaults)
}

/** One cover item per album (all albums in [buildAlbums]), in a single pass over the library. */
fun albumCoverMediaItems(
    allItems: List<MediaItem>,
    hiddenIds: Set<Long>,
    showPrivate: Boolean,
    emptyAlbums: Set<String>
): List<MediaItem> {
    val base = if (showPrivate) allItems else allItems.filter { it.id !in hiddenIds }
    var recent: MediaItem? = null
    var camera: MediaItem? = null
    var videos: MediaItem? = null
    var screenshots: MediaItem? = null
    var favourites: MediaItem? = null
    val customCovers = HashMap<String, MediaItem>()
    for (item in base) {
        recent = item
        if (item.isCameraBucket()) camera = item
        if (item.isVideo) videos = item
        if (item.isScreenshot) screenshots = item
        if (item.isFavourite) favourites = item
        if (item.isCustomAlbum) {
            val current = customCovers[item.bucket]
            if (current == null || item.dateMillis >= current.dateMillis) {
                customCovers[item.bucket] = item
            }
        }
    }
    val covers = ArrayList<MediaItem>()
    listOfNotNull(recent, camera, videos, screenshots, favourites).forEach { covers.add(it) }
    customCovers.values.forEach { covers.add(it) }
    return covers.distinctBy { it.id }
}

fun matchesQuickType(item: MediaItem, type: QuickType): Boolean = when (type) {
    QuickType.MOTION_PHOTO -> item.isMotionPhoto
    QuickType.GIF -> item.isGif
    QuickType.PANORAMA -> item.isPanorama
    QuickType.SCREEN_RECORDINGS -> item.isScreenRecording
    QuickType.HDR -> item.isHdr
}

fun mediaTypeCounts(items: List<MediaItem>): List<Pair<QuickType, Int>> =
    QuickType.entries.map { type -> type to items.count { matchesQuickType(it, type) } }

fun cleanupSuggestions(items: List<MediaItem>): List<MediaItem> =
    items.filter { it.size > 10L * 1024L * 1024L }.sortedByDescending { it.size }

fun customAlbumNames(
    allItems: List<MediaItem>,
    hiddenIds: Set<Long>,
    showPrivate: Boolean
): List<String> {
    val base = if (showPrivate) allItems else allItems.filter { it.id !in hiddenIds }
    return base.filter { it.isCustomAlbum }
        .map { it.bucket }
        .distinct()
        .sortedBy { it.lowercase(Locale.ROOT) }
}

fun cleanAlbumName(raw: String): String =
    raw.trim().replace('/', ' ').replace('\\', ' ').replace(Regex("\\s+"), " ").take(60)

fun withPreservedExtension(newName: String, oldName: String): String {
    val trimmed = newName.trim()
    if (trimmed.isEmpty()) return oldName
    if (trimmed.contains('.')) return trimmed
    val dot = oldName.lastIndexOf('.')
    return if (dot > 0) trimmed + oldName.substring(dot) else trimmed
}

private val DAY_MONTH = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
private val DAY_MONTH_YEAR = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
private val MONTH_YEAR = DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH)
private val TIME_ONLY = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)
private val INFO_DATE = DateTimeFormatter.ofPattern("d MMMM yyyy 'at' h:mm a", Locale.ENGLISH)

fun dayOf(millis: Long): LocalDate =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()

fun formatDateHeader(date: LocalDate, today: LocalDate): String =
    if (date.year == today.year) date.format(DAY_MONTH) else date.format(DAY_MONTH_YEAR)

fun viewerTitle(millis: Long, today: LocalDate): String {
    val date = dayOf(millis)
    return if (date == today) "Today" else date.format(DAY_MONTH_YEAR)
}

fun viewerTime(millis: Long): String =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())
        .format(TIME_ONLY).lowercase(Locale.ENGLISH)

fun formatInfoDate(millis: Long): String {
    val raw = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(INFO_DATE)
    return raw.replace("AM", "am").replace("PM", "pm")
}

fun monthYearLabel(date: LocalDate): String = date.format(MONTH_YEAR)

fun formatFullDate(millis: Long): String =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())
        .format(DAY_MONTH_YEAR).lowercase(Locale.ENGLISH)

fun formatDuration(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0) String.format(Locale.ENGLISH, "%d:%02d:%02d", hours, minutes, seconds)
    else String.format(Locale.ENGLISH, "%02d:%02d", minutes, seconds)
}

fun formatSize(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.ENGLISH, "%.0f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024.0) return String.format(Locale.ENGLISH, "%.1f MB", mb)
    return String.format(Locale.ENGLISH, "%.2f GB", mb / 1024.0)
}

// ---- Info panel data ----

data class PhotoInfo(
    val gps: String? = null,
    val cameraTitle: String? = null,
    val cameraDetails: String? = null,
    val resolutionLine: String = ""
)

fun loadPhotoInfo(context: Context, item: MediaItem): PhotoInfo {
    var gps: String? = null
    var cameraTitle: String? = null
    var cameraDetails: String? = null
    if (!item.isVideo) {
        runCatching {
            context.contentResolver.openInputStream(item.uri)?.use { stream ->
                val exif = ExifInterface(stream)
                val latLong = FloatArray(2)
                if (exif.getLatLong(latLong)) {
                    val ns = if (latLong[0] >= 0) "N" else "S"
                    val ew = if (latLong[1] >= 0) "E" else "W"
                    gps = String.format(
                        Locale.ENGLISH, "%.4f° %s, %.4f° %s",
                        kotlin.math.abs(latLong[0]), ns, kotlin.math.abs(latLong[1]), ew
                    )
                }
                val make = exif.getAttribute(ExifInterface.TAG_MAKE)?.trim().orEmpty()
                val model = exif.getAttribute(ExifInterface.TAG_MODEL)?.trim().orEmpty()
                if (make.isNotEmpty() || model.isNotEmpty()) {
                    cameraTitle = listOf(make, model).filter { it.isNotEmpty() }.distinct().joinToString(" ")
                }
                val parts = ArrayList<String>()
                exif.getAttribute(ExifInterface.TAG_F_NUMBER)?.takeIf { it.isNotBlank() }?.let {
                    parts += "f/${it.trim()}"
                }
                exif.getAttribute(ExifInterface.TAG_EXPOSURE_TIME)?.takeIf { it.isNotBlank() }?.let { raw ->
                    val sec = raw.trim().toDoubleOrNull()
                    if (sec != null && sec > 0) {
                        parts += if (sec < 1.0) "1/${(1.0 / sec).roundToInt()} s" else "${raw.trim()} s"
                    }
                }
                (exif.getAttribute("ISOSpeedRatings") ?: exif.getAttribute("PhotographicSensitivity"))?.takeIf { it.isNotBlank() }?.let {
                    parts += "ISO ${it.trim()}"
                }
                exif.getAttribute(ExifInterface.TAG_FOCAL_LENGTH)?.takeIf { it.isNotBlank() }?.let { raw ->
                    val f = raw.trim().toDoubleOrNull()
                    if (f != null) parts += String.format(Locale.ENGLISH, "%.0f mm", f)
                }
                if (parts.isNotEmpty()) cameraDetails = parts.joinToString(" · ")
            }
        }
    }
    val extension = item.name.substringAfterLast('.', "").uppercase(Locale.ROOT).ifEmpty {
        when {
            item.mime.contains("jpeg", true) -> "JPEG"
            item.mime.contains("png", true) -> "PNG"
            item.mime.contains("webp", true) -> "WEBP"
            item.mime.contains("gif", true) -> "GIF"
            item.mime.startsWith("video/") -> item.mime.substringAfter('/').uppercase(Locale.ROOT)
            else -> item.mime.substringAfter('/').uppercase(Locale.ROOT)
        }
    }
    val parts = ArrayList<String>()
    if (item.width > 0 && item.height > 0) {
        val kp = (item.width.toLong() * item.height / 1000.0)
        parts += if (kp > 1000) String.format(Locale.ENGLISH, "%.1fMP", kp / 1000.0)
        else "${kp.roundToInt()}KP"
        parts += "${item.width} × ${item.height}"
    }
    if (item.size > 0) parts += formatSize(item.size)
    parts += extension.ifEmpty { "FILE" }
    if (item.isVideo && item.durationMs > 0) parts += formatDuration(item.durationMs)
    return PhotoInfo(
        gps = gps,
        cameraTitle = cameraTitle,
        cameraDetails = cameraDetails,
        resolutionLine = parts.joinToString(" | ")
    )
}

fun shortenPath(path: String): String {
    val clean = path.replace('\\', '/').trimStart('/')
    val withoutStorage = clean
        .removePrefix("storage/emulated/0/")
        .removePrefix("sdcard/")
        .removePrefix("mnt/media_rw/")
    val full = "Phone/$withoutStorage"
    if (full.length <= 40) return full
    val cut = full.lastIndexOf('/', 36).coerceAtLeast(0)
    if (cut <= 6) return full.take(37) + "…"
    return full.substring(0, cut) + "/…"
}

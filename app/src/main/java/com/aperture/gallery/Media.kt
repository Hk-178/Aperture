package com.aperture.gallery

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

const val THUMB_PX = 240

const val ALBUM_RECENT = "sys:recent"
const val ALBUM_CAMERA = "sys:camera"
const val ALBUM_VIDEOS = "sys:videos"
const val ALBUM_SCREENSHOTS = "sys:screenshots"
const val ALBUM_FAVOURITES = "sys:favourites"
const val ALBUM_PRIVATE = "sys:private"
const val BUCKET_PREFIX = "bucket:"

private const val PREFS = "aperture_prefs"
private const val KEY_SORT_BOTTOM = "sort_at_bottom"
private const val KEY_AUTOPLAY = "autoplay_muted"
private const val KEY_PRIVATE_ALBUM = "show_private_album"
private const val KEY_IMMERSIVE = "view_immersive"
private const val KEY_COLUMNS = "grid_columns"
private const val KEY_PINNED = "pinned_albums"
private const val KEY_HIDDEN = "hidden_items"
private const val KEY_FAVOURITES = "local_favourites"
private const val KEY_EDITED = "local_edited"
private const val KEY_DISPLAY_MODE = "display_mode"
private const val KEY_ERASE_EXIF = "erase_exif_on_share"
private const val KEY_COMPAT_SHARE = "compat_share"
private const val KEY_EDIT_SAVING = "edit_saving"
private const val KEY_UNPINNED = "unpinned_albums"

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

enum class DisplayMode(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    SYSTEM("System")
}

enum class EditSaving(val label: String) {
    ASK("Always ask"),
    COPY("Save as copy"),
    REPLACE("Replace original")
}

enum class QuickType(val label: String, val icon: Int) {
    MOTION_PHOTO("Motion Photo", R.drawable.ic_motion_photo),
    GIF("GIF", R.drawable.ic_gif),
    PANORAMA("Panorama", R.drawable.ic_panorama),
    SCREEN_RECORDINGS("Screen recordings", R.drawable.ic_screen_record),
    HDR("Dolby Vision/HDR", R.drawable.ic_hdr)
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
    val isMotionPhoto: Boolean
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
}

data class AlbumsResult(
    val pinned: List<Album>,
    val more: List<Album>
)

class GalleryState(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private var refreshJob: Job? = null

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

    var pinnedAlbums by mutableStateOf(prefs.getStringSet(KEY_PINNED, emptySet()).orEmpty().toSet())
        private set
    var hiddenIds by mutableStateOf(readLongSet(prefs, KEY_HIDDEN))
        private set
    var localFavourites by mutableStateOf(readLongSet(prefs, KEY_FAVOURITES))
        private set
    var localEdited by mutableStateOf(readLongSet(prefs, KEY_EDITED))
        private set
    var displayMode by mutableStateOf(
        DisplayMode.entries.firstOrNull { it.name == prefs.getString(KEY_DISPLAY_MODE, null) } ?: DisplayMode.DARK
    )
        private set
    var eraseExifOnShare by mutableStateOf(prefs.getBoolean(KEY_ERASE_EXIF, false))
        private set
    var compatShare by mutableStateOf(prefs.getBoolean(KEY_COMPAT_SHARE, false))
        private set
    var editSaving by mutableStateOf(
        EditSaving.entries.firstOrNull { it.name == prefs.getString(KEY_EDIT_SAVING, null) } ?: EditSaving.ASK
    )
        private set
    var unpinnedAlbums by mutableStateOf(prefs.getStringSet(KEY_UNPINNED, emptySet()).orEmpty().toSet())
        private set
    var trashed by mutableStateOf<List<MediaItem>>(emptyList())
        private set
    var quickType by mutableStateOf<QuickType?>(null)

    var filter by mutableStateOf(MediaFilter.ALL)
    var query by mutableStateOf("")
    var searchOpen by mutableStateOf(false)
    var selecting by mutableStateOf(false)
    var selectedIds by mutableStateOf<Set<Long>>(emptySet())

    fun refresh() {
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

    fun updateDisplayMode(value: DisplayMode) {
        displayMode = value
        prefs.edit().putString(KEY_DISPLAY_MODE, value.name).apply()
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

    fun isPinned(key: String): Boolean =
        key in pinnedAlbums ||
            (key.startsWith(BUCKET_PREFIX) && appNamedBucket(key.removePrefix(BUCKET_PREFIX)) && key !in unpinnedAlbums)

    fun setPinned(key: String, pinned: Boolean) {
        if (pinned) {
            pinnedAlbums = pinnedAlbums + key
            unpinnedAlbums = unpinnedAlbums - key
        } else {
            pinnedAlbums = pinnedAlbums - key
            unpinnedAlbums = unpinnedAlbums + key
        }
        prefs.edit()
            .putStringSet(KEY_PINNED, pinnedAlbums.toSet())
            .putStringSet(KEY_UNPINNED, unpinnedAlbums.toSet())
            .apply()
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
    }

    fun startSelecting() {
        selecting = true
        selectedIds = emptySet()
        closeSearch()
    }

    fun toggleSelected(id: Long) {
        selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
    }

    fun clearSelection() {
        selecting = false
        selectedIds = emptySet()
    }
}

private fun readLongSet(prefs: android.content.SharedPreferences, key: String): Set<Long> =
    prefs.getStringSet(key, emptySet()).orEmpty().mapNotNull { it.toLongOrNull() }.toSet()

private fun writeLongSet(prefs: android.content.SharedPreferences, key: String, value: Set<Long>) {
    prefs.edit().putStringSet(key, value.map { it.toString() }.toSet()).apply()
}

private fun queryMedia(context: Context, localFavourites: Set<Long>): List<MediaItem> {
    val collection = MediaStore.Files.getContentUri("external")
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
    val cursor = context.contentResolver.query(
        collection,
        projection.toTypedArray(),
        selection,
        args,
        "${MediaStore.MediaColumns.DATE_ADDED} ASC, ${MediaStore.MediaColumns._ID} ASC"
    ) ?: return emptyList()

    cursor.use { c ->
        val idIdx = c.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
        val nameIdx = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
        val mimeIdx = c.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
        val dateIdx = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED)
        val sizeIdx = c.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
        val widthIdx = c.getColumnIndexOrThrow(MediaStore.MediaColumns.WIDTH)
        val heightIdx = c.getColumnIndexOrThrow(MediaStore.MediaColumns.HEIGHT)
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
            val uri = ContentUris.withAppendedId(
                if (isVideo) MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                else MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                id
            )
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
                isMotionPhoto = motion
            )
        }
    }
    return result.sortedWith(compareBy<MediaItem> { it.dateMillis }.thenBy { it.id })
}

private fun queryTrashed(context: Context): List<MediaItem> {
    val collection = MediaStore.Files.getContentUri("external")
    val projection = arrayOf(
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
    val selection = "${MediaStore.Files.FileColumns.MEDIA_TYPE} IN (?, ?) AND ${MediaStore.MediaColumns.IS_TRASHED} = 1"
    val args = arrayOf(
        MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE.toString(),
        MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO.toString()
    )
    val result = ArrayList<MediaItem>()
    val cursor = context.contentResolver.query(
        collection, projection, selection, args,
        "${MediaStore.MediaColumns.DATE_ADDED} DESC"
    ) ?: return emptyList()
    cursor.use { c ->
        val idIdx = c.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
        val nameIdx = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
        val mimeIdx = c.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
        val dateIdx = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED)
        val sizeIdx = c.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
        val widthIdx = c.getColumnIndexOrThrow(MediaStore.MediaColumns.WIDTH)
        val heightIdx = c.getColumnIndexOrThrow(MediaStore.MediaColumns.HEIGHT)
        val bucketIdx = c.getColumnIndex(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME)
        val typeIdx = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MEDIA_TYPE)
        val durationIdx = c.getColumnIndex(MediaStore.Video.VideoColumns.DURATION)
        while (c.moveToNext()) {
            val id = c.getLong(idIdx)
            val isVideo = c.getInt(typeIdx) == MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO
            val name = c.getString(nameIdx) ?: "Untitled"
            val mime = c.getString(mimeIdx) ?: if (isVideo) "video/*" else "image/*"
            val bucket = c.getString(bucketIdx)?.takeIf { it.isNotBlank() } ?: "Other"
            val uri = ContentUris.withAppendedId(
                if (isVideo) MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                else MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                id
            )
            result += MediaItem(
                id = id, uri = uri, name = name, mime = mime, isVideo = isVideo,
                dateMillis = c.getLong(dateIdx) * 1000L,
                durationMs = if (durationIdx >= 0 && isVideo) c.getLong(durationIdx).coerceAtLeast(0L) else 0L,
                width = if (widthIdx >= 0) c.getInt(widthIdx) else 0,
                height = if (heightIdx >= 0) c.getInt(heightIdx) else 0,
                size = if (sizeIdx >= 0) c.getLong(sizeIdx) else 0L,
                bucket = bucket, path = name, isFavourite = false, isMotionPhoto = false
            )
        }
    }
    return result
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
    else -> "Album"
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

fun buildAlbums(
    allItems: List<MediaItem>,
    hiddenIds: Set<Long>,
    showPrivate: Boolean,
    pinnedKeys: Set<String>,
    unpinnedKeys: Set<String> = emptySet()
): AlbumsResult {
    val base = if (showPrivate) allItems else allItems.filter { it.id !in hiddenIds }
    val custom = base
        .filter { it.isCustomAlbum }
        .groupBy { it.bucket }
        .map { (bucket, list) -> Album(BUCKET_PREFIX + bucket, bucket, list) }
        .sortedBy { it.name.lowercase(Locale.ROOT) }
    fun isPinned(album: Album): Boolean =
        album.key in pinnedKeys || (appNamedBucket(album.name) && album.key !in unpinnedKeys)
    val pinned = buildList {
        add(Album(ALBUM_RECENT, "Recent", base))
        add(Album(ALBUM_CAMERA, "Camera", base.filter { it.isCameraBucket() }))
        add(Album(ALBUM_VIDEOS, "Videos", base.filter { it.isVideo }))
        add(Album(ALBUM_SCREENSHOTS, "Screenshots", base.filter { it.isScreenshot }))
        addAll(custom.filter(::isPinned))
        add(Album(ALBUM_FAVOURITES, "Favourites", base.filter { it.isFavourite }))
    }
    val more = custom.filter { !isPinned(it) }
    return AlbumsResult(pinned, more)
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

fun cleanupSuggestions(items: List<MediaItem>): List<MediaItem> {
    val duplicates = items
        .groupBy { "${it.name.lowercase(Locale.ROOT)}|${it.size}" }
        .values
        .filter { it.size > 1 }
        .flatMap { it.drop(1) }
    val large = items.filter { it.isVideo && it.size > 200L * 1024L * 1024L }
    return (duplicates + large).distinctBy { it.id }.take(30)
}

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
private val FULL_DATE = DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", Locale.ENGLISH)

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

fun monthYearLabel(date: LocalDate): String = date.format(MONTH_YEAR)

fun formatFullDate(millis: Long): String =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())
        .format(FULL_DATE).lowercase(Locale.ENGLISH)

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
    if (kb < 1024.0) return String.format(Locale.ENGLISH, "%.1f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024.0) return String.format(Locale.ENGLISH, "%.1f MB", mb)
    return String.format(Locale.ENGLISH, "%.2f GB", mb / 1024.0)
}

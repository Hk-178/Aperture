package com.aperture.gallery

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.icons.SfIcon

/**
 * Single place for every icon the app uses.
 *
 * Screens never call an icon library directly: they pass one of these ids to
 * [AppIcon]. Each id is backed by an SF Symbols name from glasmio-icons, or by
 * a drawable for brand marks that have no SF Symbol. Swapping the icon source
 * later is a change to this file only.
 */
object Icons {
    // Brand / launcher artwork keeps its drawable.
    @DrawableRes val appIcon = R.drawable.ic_launcher_foreground
    @DrawableRes val googlePhotos = R.drawable.ic_google_photos

    // Aperture icons, still addressed by their drawable ids so every existing
    // call site keeps working; [symbolFor] maps each to its SF Symbol.
    @DrawableRes val albums = R.drawable.ic_albums
    @DrawableRes val back = R.drawable.ic_back
    @DrawableRes val broom = R.drawable.ic_broom
    @DrawableRes val camera = R.drawable.ic_camera
    @DrawableRes val check = R.drawable.ic_check
    @DrawableRes val chevronDown = R.drawable.ic_chevron_down
    @DrawableRes val chevronRight = R.drawable.ic_chevron_right
    @DrawableRes val chevronUpDown = R.drawable.ic_chevron_up_down
    @DrawableRes val close = R.drawable.ic_close
    @DrawableRes val collage = R.drawable.ic_collage
    @DrawableRes val contact = R.drawable.ic_contact
    @DrawableRes val copy = R.drawable.ic_copy
    @DrawableRes val create = R.drawable.ic_create
    @DrawableRes val delete = R.drawable.ic_delete
    @DrawableRes val restore = R.drawable.ic_restore
    @DrawableRes val dragHandle = R.drawable.ic_drag_handle
    @DrawableRes val edit = R.drawable.ic_edit
    @DrawableRes val eraser = R.drawable.ic_eraser
    @DrawableRes val filter = R.drawable.ic_filter
    @DrawableRes val folder = R.drawable.ic_folder
    @DrawableRes val folderArrow = R.drawable.ic_folder_arrow
    @DrawableRes val gif = R.drawable.ic_gif
    @DrawableRes val hdr = R.drawable.ic_hdr
    @DrawableRes val heart = R.drawable.ic_heart
    @DrawableRes val heartFill = R.drawable.ic_heart_fill
    @DrawableRes val help = R.drawable.ic_help
    @DrawableRes val info = R.drawable.ic_info
    @DrawableRes val layout = R.drawable.ic_layout
    @DrawableRes val lock = R.drawable.ic_lock
    @DrawableRes val more = R.drawable.ic_more
    @DrawableRes val motionPhoto = R.drawable.ic_motion_photo
    @DrawableRes val move = R.drawable.ic_move
    @DrawableRes val mute = R.drawable.ic_mute
    @DrawableRes val panorama = R.drawable.ic_panorama
    @DrawableRes val pause = R.drawable.ic_pause
    @DrawableRes val pdf = R.drawable.ic_pdf
    @DrawableRes val photos = R.drawable.ic_photos
    @DrawableRes val play = R.drawable.ic_play
    @DrawableRes val plus = R.drawable.ic_plus
    @DrawableRes val portrait = R.drawable.ic_portrait
    @DrawableRes val screenRecord = R.drawable.ic_screen_record
    @DrawableRes val search = R.drawable.ic_search
    @DrawableRes val share = R.drawable.ic_share
    @DrawableRes val sliders = R.drawable.ic_sliders
    @DrawableRes val sparkles = R.drawable.ic_sparkles
    @DrawableRes val stickers = R.drawable.ic_stickers
    @DrawableRes val video = R.drawable.ic_video
    @DrawableRes val videoEditor = R.drawable.ic_video_editor
    @DrawableRes val volume = R.drawable.ic_volume
    @DrawableRes val wallpaper = R.drawable.ic_wallpaper

    /**
     * Drawable id -> SF Symbols name. Names must exist in the SFCompose
     * catalog; the trimmed catalog in assets is packaged from the symbols
     * referenced by this app and the Glasmio libraries.
     */
    val symbolFor: Map<Int, String> = mapOf(
        albums to "rectangle.stack",
        back to "chevron.left",
        broom to "sparkles",
        camera to "camera",
        check to "checkmark",
        chevronDown to "chevron.down",
        chevronRight to "chevron.right",
        chevronUpDown to "chevron.up.chevron.down",
        close to "xmark",
        collage to "rectangle.3.group",
        contact to "person.crop.circle",
        copy to "document.on.document",
        create to "wand.and.sparkles",
        delete to "trash",
        restore to "arrow.uturn.backward",
        dragHandle to "line.3.horizontal",
        edit to "pencil",
        eraser to "eraser",
        filter to "line.3.horizontal.decrease",
        folder to "folder",
        folderArrow to "folder.badge.plus",
        gif to "rectangle.stack.badge.play",
        hdr to "sun.max",
        heart to "heart",
        heartFill to "heart.fill",
        help to "questionmark.circle",
        info to "info.circle",
        layout to "square.grid.2x2",
        lock to "lock",
        more to "ellipsis",
        motionPhoto to "livephoto",
        move to "arrow.up.and.down.and.arrow.left.and.right",
        mute to "speaker.slash",
        panorama to "pano",
        pause to "pause.fill",
        pdf to "richtext.page",
        photos to "photo.on.rectangle",
        play to "play.fill",
        plus to "plus",
        portrait to "person.crop.rectangle",
        screenRecord to "record.circle",
        search to "magnifyingglass",
        share to "square.and.arrow.up",
        sliders to "slider.horizontal.3",
        sparkles to "sparkles",
        stickers to "square.on.square",
        video to "video",
        videoEditor to "film",
        volume to "speaker.wave.2",
        wallpaper to "photo"
    )
}

/**
 * The only icon entry point in the app. Renders an SF Symbol through
 * glasmio-icons when the id has one, otherwise the original drawable.
 */
@Composable
fun AppIcon(
    @DrawableRes id: Int,
    modifier: Modifier = Modifier,
    tint: Color = LocalPalette.current.text,
    contentDescription: String? = null,
    size: Dp? = null,
    symbol: String? = null
) {
    val resolvedSymbol = symbol ?: Icons.symbolFor[id]
    if (resolvedSymbol != null) {
        // Measure the glyph at the slot the caller actually gave us. SfIcon
        // fits the ink to its `size` parameter, so passing the default 24 dp
        // inside a 14 dp box made checkmarks overflow their column.
        BoxWithConstraints(modifier = modifier) {
            val slot = size ?: when {
                constraints.hasBoundedWidth -> maxWidth
                constraints.hasBoundedHeight -> maxHeight
                else -> 24.dp
            }
            SfIcon(
                systemName = resolvedSymbol,
                contentDescription = contentDescription,
                modifier = if (constraints.hasBoundedWidth && constraints.hasBoundedHeight) {
                    Modifier.matchParentSize()
                } else {
                    Modifier.size(slot)
                },
                tint = if (tint == Color.Unspecified) LocalContentColor.current else tint,
                size = slot
            )
        }
    } else {
        Image(
            painter = painterResource(id),
            contentDescription = contentDescription,
            modifier = modifier,
            colorFilter = if (tint == Color.Unspecified) null else ColorFilter.tint(tint)
        )
    }
}

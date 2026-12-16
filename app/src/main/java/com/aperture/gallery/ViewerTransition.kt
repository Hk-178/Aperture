package com.aperture.gallery

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class ViewerPhase { Closed, Open, Dragging, Settling, Closing }

/**
 * One holder for every viewer transition value. It is created by the screen that hosts the
 * grid and the viewer, so pager pages and item keys never reset the Animatables.
 */
@Stable
class ViewerTransitionState {
    /** Finger / predictive-back translation in pixels. */
    val translation = Animatable(Offset.Zero, Offset.VectorConverter)

    /** Uniform scale, locked on both axes. */
    val scale = Animatable(1f)

    /** Container transform clip progress: 0 = grid thumbnail bounds, 1 = viewer bounds. */
    val clipProgress = Animatable(0f)

    var phase by mutableStateOf(ViewerPhase.Closed)
    var itemId: Long? = null

    /** 0..1 progress shared by drag, background fade, overlays and filmstrip. */
    var dragProgress by mutableFloatStateOf(0f)

    /** Grid thumbnail bounds in root coordinates, read at release time. */
    var thumbRect by mutableStateOf<Rect?>(null)

    var screenHeight by mutableFloatStateOf(0f)

    /** Release velocity in pixels per second. */
    var releaseVelocity by mutableStateOf(Offset.Zero)

    /** Serializes the pointer drag, predictive back and settle/close animations. */
    val mutex = Mutex()

    fun progressFor(offsetY: Float, heightPx: Float): Float {
        val h = if (heightPx > 0f) heightPx else 1f
        return (kotlin.math.abs(offsetY) / h * 2f).coerceIn(0f, 1f)
    }

    fun open(scope: CoroutineScope, animations: Boolean, id: Long, origin: Rect?, heightPx: Float) {
        itemId = id
        thumbRect = origin
        if (heightPx > 0f) screenHeight = heightPx
        dragProgress = 0f
        releaseVelocity = Offset.Zero
        phase = ViewerPhase.Open
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            mutex.withLock {
                translation.snapTo(Offset.Zero)
                scale.snapTo(1f)
                if (origin != null && animations) {
                    clipProgress.snapTo(0f)
                    clipProgress.animateTo(1f, appSpringSpec(true))
                } else {
                    clipProgress.snapTo(1f)
                }
            }
        }
    }

    /** Reset while the viewer is already removed from composition. */
    suspend fun resetHidden() {
        translation.snapTo(Offset.Zero)
        scale.snapTo(1f)
        clipProgress.snapTo(0f)
        dragProgress = 0f
        releaseVelocity = Offset.Zero
        thumbRect = null
        itemId = null
        phase = ViewerPhase.Closed
    }
}

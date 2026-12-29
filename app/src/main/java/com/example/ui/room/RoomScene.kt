package com.example.ui.room

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.Context
import android.graphics.Color
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.view.ViewGroup
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject

/** Long enough for the dashboard's own first frames and data to go first. */
private const val LOAD_DELAY_MS = 450L

/** The entrance plays once per app start, not on every visit to Home. */
private var hasEntered = false

private fun animationsOff(context: Context): Boolean =
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

/** Phones short of memory or saving battery get the flat picture. */
private fun canRun3d(context: Context): Boolean {
    val memory = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    val power = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    return !memory.isLowRamDevice && !power.isPowerSaveMode
}

/** Holds the web view outside the scrolling list, so scrolling away and back does not reload it. */
@Stable
class RoomSceneState internal constructor(private val context: Context) {
    internal var view by mutableStateOf<WebView?>(null)
        private set
    internal var ready by mutableStateOf(false)
        private set
    /** The room has been given its data, so it can take over from the picture. */
    internal var drawn by mutableStateOf(false)
        private set
    private val still = animationsOff(context)

    @SuppressLint("SetJavaScriptEnabled")
    internal fun load() {
        if (view != null || !canRun3d(context)) return
        // Throws when the phone has no working WebView; the picture stays up.
        view = runCatching {
            WebView(context).apply {
                setBackgroundColor(Color.TRANSPARENT)
                isVerticalScrollBarEnabled = false
                isHorizontalScrollBarEnabled = false
                isFocusable = false
                settings.javaScriptEnabled = true
                settings.blockNetworkLoads = true
                settings.allowContentAccess = false
                webViewClient = object : WebViewClient() {
                    override fun onPageFinished(page: WebView, url: String?) {
                        // Missing when WebGL could not start.
                        page.evaluateJavascript("typeof window.room") { if (it == "\"object\"") ready = true }
                    }

                    @RequiresApi(Build.VERSION_CODES.O)
                    override fun onRenderProcessGone(page: WebView, detail: RenderProcessGoneDetail?): Boolean {
                        close()
                        return true
                    }
                }
                loadUrl("file:///android_asset/room/room.html")
            }
        }.getOrNull()
    }

    internal fun show(data: RoomData, night: Boolean) {
        val json = JSONObject()
            .put("still", still)
            .put("settled", hasEntered)
            .put("live", data.live)
            .put("night", night)
            .put("people", JSONArray(data.people.map {
                JSONObject().put("id", it.id).put("initials", it.initials).put("here", it.here)
            }))
            .put("events", JSONArray(data.banners.map { JSONObject().put("ready", it.ready).put("color", "#%06X".format(0xFFFFFF and it.color.toArgb())) }))
            .put("projects", JSONArray(data.builds.map { JSONObject().put("shipped", it.shipped) }))
        view?.evaluateJavascript("room.set($json)", null)
        drawn = view != null
        // An empty room has no entrance to spend, so signing in does not use it up.
        if (data.people.isNotEmpty() || data.banners.isNotEmpty() || data.builds.isNotEmpty()) hasEntered = true
    }

    internal fun turn(share: Float) {
        if (ready) view?.evaluateJavascript("room.turn($share)", null)
    }

    internal fun release() {
        if (ready) view?.evaluateJavascript("room.release()", null)
    }

    internal fun close() {
        ready = false
        drawn = false
        view?.let {
            (it.parent as? ViewGroup)?.removeView(it)
            it.destroy()
        }
        view = null
    }
}

@Composable
fun rememberRoomScene(): RoomSceneState {
    val context = LocalContext.current
    val state = remember(context) { RoomSceneState(context) }
    LaunchedEffect(state) {
        delay(LOAD_DELAY_MS)
        state.load()
    }
    DisposableEffect(state) { onDispose { state.close() } }
    return state
}

/**
 * The Geek Room itself. Tap the tags, banners or bench to open what they stand for; drag sideways
 * to look around. Everything it opens is also reachable from the page below it.
 */
@Composable
fun RoomScene(
    state: RoomSceneState,
    data: RoomData,
    night: Boolean,
    /** Null when nothing in the room can be opened yet, as on the sign-in screen. */
    onOpen: ((RoomSpot) -> Unit)?,
    modifier: Modifier = Modifier,
    /** Holds the 3D room back until its data has arrived, so its entrance shows real people and events. */
    waiting: Boolean = false,
    description: String = data.describe()
) {
    val open by rememberUpdatedState(onOpen ?: {})
    LaunchedEffect(state.ready, data, night, waiting) { if (state.ready && !waiting) state.show(data, night) }
    val shown by animateFloatAsState(if (state.drawn) 1f else 0f, tween(260), label = "room_3d")

    Box(
        modifier.semantics {
            contentDescription = description
            if (onOpen != null) customActions = listOf(
                CustomAccessibilityAction("Open attendance") { open(RoomSpot.PEOPLE); true },
                CustomAccessibilityAction("Open events") { open(RoomSpot.EVENTS); true },
                CustomAccessibilityAction("Open projects") { open(RoomSpot.PROJECTS); true }
            )
        }
    ) {
        if (shown < 1f) RoomPicture(data, night, Modifier.fillMaxSize().graphicsLayer { alpha = 1f - shown * shown })
        state.view?.let { view ->
            AndroidView(
                factory = {
                    (view.parent as? ViewGroup)?.removeView(view)
                    view
                },
                modifier = Modifier.fillMaxSize().graphicsLayer { alpha = shown }
            )
        }
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures { point -> roomSpotAt(point, size.toSize())?.let { open(it) } }
                }
                .pointerInput(state) {
                    detectHorizontalDragGestures(onDragEnd = state::release, onDragCancel = state::release) { change, amount ->
                        change.consume()
                        state.turn(amount / size.width)
                    }
                }
        )
    }
}

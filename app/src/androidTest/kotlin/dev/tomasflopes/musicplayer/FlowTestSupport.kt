package dev.tomasflopes.musicplayer

import android.Manifest
import android.app.UiAutomation
import android.content.Context
import android.graphics.Rect
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import dagger.hilt.android.EntryPointAccessors
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.ports.MusicRoot
import dev.tomasflopes.musicplayer.core.model.ports.ScanPhase
import dev.tomasflopes.musicplayer.core.tags.SampleLibrary
import dev.tomasflopes.musicplayer.debug.TestGraph
import dev.tomasflopes.musicplayer.playback.PlaybackController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertNotEquals

internal const val UI_WAIT_MS = 10_000L
internal const val PLAY_WAIT_MS = 5_000L
private const val SCAN_WAIT_MS = 30_000L
private const val POLL_MS = 100L
private const val SAMPLE_MIN = 20
private const val SWIPE_STEPS = 12
private const val SWIPE_STEP_MS = 16L
private const val SWIPE_FROM = 0.75f
private const val SWIPE_TO = 0.05f

internal class Screen {
    private val automation: UiAutomation =
        InstrumentationRegistry
            .getInstrumentation()
            .uiAutomation

    fun find(label: String): AccessibilityNodeInfo? = nodes().firstOrNull { label in it.labels() }

    fun waitFor(
        label: String,
        timeoutMs: Long = UI_WAIT_MS,
    ): AccessibilityNodeInfo = until("'$label' on screen", timeoutMs) { find(label) }

    fun <T : Any> until(
        what: String,
        timeoutMs: Long,
        probe: () -> T?,
    ): T {
        val deadline = SystemClock.uptimeMillis() + timeoutMs
        while (SystemClock.uptimeMillis() <= deadline) {
            // Without this the cache can keep a button's old label for good.
            automation.clearCache()
            probe()?.let { return it }
            Thread.sleep(POLL_MS)
        }
        throw AssertionError("Timed out after $timeoutMs ms waiting for $what")
    }

    fun click(node: AccessibilityNodeInfo) {
        var target: AccessibilityNodeInfo? = node
        while (target != null && !target.isClickable) {
            target = target.parent
        }
        val clickable = checkNotNull(target) { "nothing clickable at or above ${node.labels()}" }
        check(clickable.performAction(AccessibilityNodeInfo.ACTION_CLICK)) { "the click was refused" }
    }

    fun bounds(label: String): Rect = Rect().also(waitFor(label)::getBoundsInScreen)

    fun swipeAway(
        label: String,
        toEnd: Boolean = false,
    ) {
        val row = bounds(label).centerY()
        val width =
            InstrumentationRegistry
                .getInstrumentation()
                .targetContext.resources.displayMetrics.widthPixels
        val right = (width * SWIPE_FROM).toInt()
        val left = (width * SWIPE_TO).toInt()
        val from = if (toEnd) width - right else right
        val to = if (toEnd) width - left else left
        val downAt = SystemClock.uptimeMillis()
        touch(downAt, MotionEvent.ACTION_DOWN, from, row)
        (1..SWIPE_STEPS).forEach {
            Thread.sleep(SWIPE_STEP_MS)
            touch(downAt, MotionEvent.ACTION_MOVE, from + (to - from) * it / SWIPE_STEPS, row)
        }
        touch(downAt, MotionEvent.ACTION_UP, to, row)
    }

    private fun touch(
        downAt: Long,
        action: Int,
        x: Int,
        y: Int,
    ) {
        val event = MotionEvent.obtain(downAt, SystemClock.uptimeMillis(), action, x.toFloat(), y.toFloat(), 0)
        event.source = InputDevice.SOURCE_TOUCHSCREEN
        check(automation.injectInputEvent(event, true)) { "the touch was refused" }
        event.recycle()
    }

    fun findChecked(checked: Boolean): AccessibilityNodeInfo? =
        nodes().firstOrNull { it.isCheckable && (it.checked == AccessibilityNodeInfo.CHECKED_STATE_TRUE) == checked }

    private fun nodes(): Sequence<AccessibilityNodeInfo> =
        automation.rootInActiveWindow
            ?.descendants()
            .orEmpty()

    private fun AccessibilityNodeInfo.descendants(): Sequence<AccessibilityNodeInfo> =
        sequence {
            yield(this@descendants)
            for (index in 0 until childCount) {
                getChild(index)?.let { yieldAll(it.descendants()) }
            }
        }

    private fun AccessibilityNodeInfo.labels(): List<String> =
        listOfNotNull(text?.toString(), contentDescription?.toString())
}

// Emulator only: the scan retires every song outside the sample folder.
internal class FlowRig {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var graph: TestGraph
    private var previousRoot: MusicRoot? = null

    val screen = Screen()

    var sampleSongs: List<Song> = emptyList()
        private set

    val sampleTitles: Set<String> get() = sampleSongs.map { it.title }.toSet()

    val playback: PlaybackController get() = graph.playback()

    fun prepare() {
        runBlocking {
            InstrumentationRegistry
                .getInstrumentation()
                .uiAutomation
                .grantRuntimePermission(context.packageName, Manifest.permission.READ_MEDIA_AUDIO)
            onMain { graph = EntryPointAccessors.fromApplication(context, TestGraph::class.java) }
            previousRoot =
                graph
                    .settings()
                    .musicRoot
                    .first()
            graph.settings().setMusicRoot(MusicRoot("content://test", "external_primary", SampleLibrary.ROOT + "/"))
            graph.scanner().requestScan()
            val songs =
                withTimeoutOrNull(SCAN_WAIT_MS) {
                    graph
                        .songs()
                        .observeSongs()
                        .first { it.size >= SAMPLE_MIN }
                }
            checkNotNull(songs) { "no sample songs after the scan: run scripts/push-samples.sh" }
            sampleSongs = songs
            val phase =
                graph
                    .scanner()
                    .progress
                    .value
                    .phase
            assertNotEquals(ScanPhase.FAILED, phase)
        }
    }

    fun restore() {
        runBlocking {
            onMain {
                if (playback.state.value.isPlaying) {
                    playback.togglePlayPause()
                }
                playback.setShuffle(false)
            }
            previousRoot?.let {
                graph.settings().setMusicRoot(it)
                graph.scanner().requestScan()
            }
        }
    }

    private suspend fun <T> onMain(block: () -> T): T = withContext(Dispatchers.Main) { block() }
}

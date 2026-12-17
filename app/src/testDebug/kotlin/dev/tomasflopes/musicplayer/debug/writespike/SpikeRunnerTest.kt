package dev.tomasflopes.musicplayer.debug.writespike

import android.content.IntentSender
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.ByteArrayOutputStream
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TestTimeSource

private class FakeDisk(
    val content: MutableMap<String, ByteArray>,
) : SpikeDisk {
    override suspend fun files() = content.keys.toList()

    override suspend fun read(path: String) = content.getValue(path)

    override suspend fun fingerprint(path: String) = content.getValue(path).inputStream().fingerprint()
}

private class FakeIndex(
    private val disk: FakeDisk,
) : MediaIndex {
    override suspend fun count() = disk.content.size

    override suspend fun await(expected: Map<String, Long?>) = 7.milliseconds
}

private class FakeCandidate(
    private val disk: FakeDisk,
    private val time: TestTimeSource,
    private val state: AccessState = AccessState.Ready,
) : WriteCandidate {
    override val id = "fake"
    var failOn: String? = null
    var renameTo: Pair<String, String>? = null
    var calls = 0
    val contents = mutableListOf<SpikeContent>()
    var sender: IntentSender? = null
    var leavesPartial = false

    override fun access() = state

    override suspend fun consentFor(batch: WriteBatch): IntentSender? = sender

    override suspend fun add(
        path: String,
        content: SpikeContent,
    ) = replace(path, content)

    override suspend fun replace(
        path: String,
        content: SpikeContent,
    ) {
        calls++
        time += calls.milliseconds
        check(path != failOn) { "boom" }
        contents += content
        if (leavesPartial) disk.content["$path.partial"] = byteArrayOf(0)
        val out = ByteArrayOutputStream()
        content.writeTo(out)
        disk.content[renameTo?.takeIf { it.first == path }?.second ?: path] = out.toByteArray()
    }

    override suspend fun delete(path: String) {
        calls++
        time += calls.milliseconds
        check(path != failOn) { "boom" }
        disk.content.remove(path)
    }
}

/** The stub android.jar gives no way to construct one. */
private fun anyIntentSender(): IntentSender {
    val field = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe").apply { isAccessible = true }
    val unsafe = field.get(null)
    val allocate = unsafe.javaClass.getMethod("allocateInstance", Class::class.java)
    return allocate.invoke(unsafe, IntentSender::class.java) as IntentSender
}

private const val HISTORY = "names/01 Plain.mp3"

@OptIn(ExperimentalCoroutinesApi::class)
class SpikeRunnerTest {
    private val time = TestTimeSource()
    private val disk = FakeDisk((1..5).associate { "bulk/00$it.mp3" to byteArrayOf(it.toByte()) }.toMutableMap())
    private val candidate = FakeCandidate(disk, time)
    private val runner =
        SpikeRunner(
            disk = disk,
            consent = { error("no screen expected") },
            index = FakeIndex(disk),
            work = NoBackgroundWork,
            clock = time,
            pid = { 42 },
        )

    @Test
    fun `a failure in the middle is listed and does not stop the rest`() =
        runTest {
            candidate.failOn = "bulk/003.mp3"

            val report = runner.replaceBulk(candidate)

            assertTrue("bulk/003.mp3: java.lang.IllegalStateException: boom" in report, report)
            assertTrue("failures 1" in report, report)
            assertTrue(candidate.calls == 5)
        }

    @Test
    fun `a wrong final name is a failure`() =
        runTest {
            candidate.renameTo = "bulk/002.mp3" to "bulk/002 (1).mp3"

            val report = runner.replaceBulk(candidate)

            assertTrue("unexpected file bulk/002 (1).mp3" in report, report)
            assertTrue("bulk/002.mp3: wrong content" in report, report)
        }

    @Test
    fun `median and slowest are of the calls`() =
        runTest {
            val report = runner.replaceBulk(candidate)

            assertTrue("total 15ms, median 3ms, slowest 5ms (bulk/005.mp3)" in report, report)
            assertTrue("MediaStore 7ms" in report, report)
            assertTrue("failures 0" in report, report)
        }

    @Test
    fun `delete removes and verifies`() =
        runTest {
            val report = runner.deleteBulk(candidate)

            assertTrue("failures 0" in report, report)
            assertTrue(disk.content.isEmpty())
        }

    @Test
    fun `a blocked candidate writes nothing`() =
        runTest {
            val blocked = FakeCandidate(disk, time, AccessState.Blocked("all files access is on"))

            val report = runner.replaceBulk(blocked)

            assertTrue("all files access is on" in report, report)
            assertTrue(blocked.calls == 0)
        }

    @Test
    fun `broken replace reports half a file`() =
        runTest {
            val report = runner.broken(HalfWriter(disk))

            assertTrue("half file" in report, report)
            assertFalse("old file intact" in report, report)
        }

    @Test
    fun `names test reports each name and tries the question mark as an add`() =
        runTest {
            disk.content.clear()
            disk.content["names/01 Plain.mp3"] = byteArrayOf(1)

            val report = runner.names(candidate)

            assertTrue("names/01 Plain.mp3: ok" in report, report)
            assertTrue("names/N01 Plain.mp3: ok" in report, report)
            assertTrue("names/N04 Que é isto?.mp3: ok" in report, report)
            assertTrue(disk.content.isEmpty())
        }

    private fun TestScope.runner(consent: ConsentHost = ConsentHost { error("no screen expected") }) =
        SpikeRunner(
            disk = disk,
            consent = consent,
            index = FakeIndex(disk),
            work = NoBackgroundWork,
            clock = testScheduler.timeSource,
            stamp = { 7 },
            pid = { 42 },
        )

    private fun historyProbe(
        title: String,
        inLibrary: Boolean = true,
    ) = LibraryProbe { SongSnapshot(1, title, 2, 3, inLibrary, 1) }

    @Test
    fun `the contents of 100 bulk files share one audio array`() =
        runTest {
            disk.content.clear()
            (1..100).forEach { disk.content["bulk/%03d.mp3".format(it)] = byteArrayOf(1, 2, 3) }

            val report = runner().replaceBulk(candidate)

            assertTrue("failures 0" in report, report)
            val bodies = candidate.contents.map { (it as BytesContent).body }
            assertTrue(bodies.size == 100 && bodies.all { it === bodies.first() })
        }

    @Test
    fun `history fails when the title of this run never shows`() =
        runTest {
            disk.content[HISTORY] = byteArrayOf(1)

            val report = runner().history(candidate, historyProbe("01 Plain.mp3 rewritten v2"))

            assertTrue("FAIL: timed out waiting for the new title after replace" in report, report)
            assertFalse("PASS" in report, report)
        }

    @Test
    fun `history fails when the song never leaves the library`() =
        runTest {
            disk.content[HISTORY] = byteArrayOf(1)

            val report = runner().history(candidate, historyProbe(titleOf(HISTORY, 7)))

            assertTrue("FAIL: timed out waiting for the song to leave the library after delete" in report, report)
            assertFalse("same song.id" in report, report)
        }

    @Test
    fun `a delete request no poll saw is not measured`() =
        runTest {
            candidate.sender = anyIntentSender()
            val consent =
                ConsentHost {
                    disk.content.clear()
                    ConsentResult(granted = true, focusLostMs = 2_000)
                }

            val report = runner(consent).deleteBulk(candidate)

            assertTrue("not measured, under 20ms" in report, report)
            assertFalse("total " in report, report)
            assertFalse("median" in report, report)
        }

    @Test
    fun `a delete request seen by the polls is timed without per file numbers`() =
        runTest {
            candidate.sender = anyIntentSender()
            val consent =
                ConsentHost {
                    disk.content.keys.toList().forEach { path ->
                        disk.content.remove(path)
                        delay(50)
                    }
                    ConsentResult(granted = true, focusLostMs = 2_000)
                }

            val report = runner(consent).deleteBulk(candidate)

            assertTrue("total 2" in report, report)
            assertFalse("median" in report, report)
        }

    @Test
    fun `focus lost too briefly for a tap is not reported as a dialog`() =
        runTest {
            candidate.sender = anyIntentSender()
            val consent = ConsentHost { ConsentResult(granted = true, focusLostMs = 80) }

            val report = runner(consent).replaceBulk(candidate)

            assertTrue("dialog unknown (focus lost 80 ms)" in report, report)
            assertFalse("dialog shown" in report, report)
        }

    @Test
    fun `background lists a partial that stays and says which process ran`() =
        runTest {
            candidate.leavesPartial = true

            val report = runner().background(candidate)

            assertTrue("unexpected file bulk/001.mp3.partial" in report, report)
            assertTrue("pid 42" in report, report)
        }
}

private class HalfWriter(
    private val disk: FakeDisk,
) : WriteCandidate by FakeCandidate(disk, TestTimeSource()) {
    override suspend fun replace(
        path: String,
        content: SpikeContent,
    ) {
        val out = ByteArrayOutputStream()
        try {
            content.writeTo(out)
        } finally {
            disk.content[path] = out.toByteArray()
        }
    }
}

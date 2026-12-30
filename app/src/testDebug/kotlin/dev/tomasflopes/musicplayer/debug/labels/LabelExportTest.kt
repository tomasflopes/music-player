package dev.tomasflopes.musicplayer.debug.labels

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class LabelExportTest {
    @Test
    fun `a header line, then one line per rated or skipped item`() {
        val session =
            testSession()
                .rateEnergy(3, 5)
                .rateMood(1, 6)
                .next()
                .skip(7)
                .rateEnergy(2, 8)

        val lines =
            LabelJson
                .export(session)
                .trimEnd()
                .lines()
                .map { Json.parseToJsonElement(it).jsonObject }

        assertEquals(3, lines.size)
        assertEquals(
            "{\"version\":1,\"created\":100,\"seed\":3,\"profiler_version\":1,\"counts\":{\"items\":70," +
                "\"songs\":60,\"repeats\":10,\"test_songs\":20,\"rated\":1,\"skipped\":1}}",
            lines[0].toString(),
        )
        val item = session.items[0]
        assertEquals(
            "{\"item\":1,\"path\":\"${item.path}\",\"size\":${item.size},\"clip_start_ms\":5000,\"energy\":3," +
                "\"mood\":1,\"repeat\":false,\"test\":${item.test},\"skipped\":false,\"time\":6}",
            lines[1].toString(),
        )
        assertEquals("null", lines[2].getValue("energy").toString())
        assertEquals("true", lines[2].getValue("skipped").toString())
    }
}

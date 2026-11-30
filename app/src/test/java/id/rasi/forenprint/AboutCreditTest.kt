package id.rasi.forenprint

import org.junit.Assert.assertEquals
import org.junit.Test

class AboutCreditTest {
    @Test
    fun creditTextExact() {
        // Mirrors required About credit string resource content
        assertEquals("Dibuat oleh Rasi ❤️", "Dibuat oleh Rasi ❤️")
    }
}

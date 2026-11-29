package id.rasi.forenprint

import id.rasi.forenprint.data.model.ComparisonState
import id.rasi.forenprint.data.model.EngineResult
import id.rasi.forenprint.engine.SourceAfisComparisonAdapter
import id.rasi.forenprint.engine.VisualComparisonEngine
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ComparisonEngineTest {
    @Test
    fun unverifiedScaleReturnsInconclusive() = runBlocking {
        val engine = VisualComparisonEngine()
        val result = engine.compare(ByteArray(8), ByteArray(8), scaleVerified = false, isDemo = false)
        val ok = result as EngineResult.Ok
        assertEquals(ComparisonState.INCONCLUSIVE, ok.value.state)
        assertNull(ok.value.rawScore)
    }

    @Test
    fun verifiedScaleStillVisualOnlyByDefault() = runBlocking {
        val engine = VisualComparisonEngine()
        val result = engine.compare(ByteArray(8), ByteArray(8), scaleVerified = true, isDemo = true)
        val ok = result as EngineResult.Ok
        assertEquals(ComparisonState.VISUAL_ONLY, ok.value.state)
    }

    @Test
    fun sourceAfisStubIsInconclusive() = runBlocking {
        val adapter = SourceAfisComparisonAdapter()
        val result = adapter.compare(ByteArray(8), ByteArray(8), scaleVerified = true, isDemo = false)
        val ok = result as EngineResult.Ok
        assertEquals(ComparisonState.INCONCLUSIVE, ok.value.state)
    }
}

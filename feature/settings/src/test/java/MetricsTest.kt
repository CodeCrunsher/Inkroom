package studio.paper.feature.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MetricsTest {
    @Test fun emptySampleIsUnknown() {
        assertNull(percentile95(emptyList()))
    }

    @Test fun usesNearestRankInMilliseconds() {
        assertEquals(19.0, percentile95((20L downTo 1L).map { it * 1_000_000 })!!, .0001)
    }

    @Test fun subMillisecondSamplesRetainPrecision() {
        assertEquals(.125, percentile95(listOf(125_000L))!!, .0001)
    }
}

package studio.paper.core.recognition

import org.junit.Assert.*
import org.junit.Test

class TrialTest {
    @Test fun symbolEquivalenceIsReportedSeparately() {
        val trial = Trial("x^2 <= 3", "x²≤3")
        assertFalse(trial.exact)
        assertTrue(trial.normalized)
    }

    @Test fun noLetterDigitGuessing() {
        assertFalse(Trial("001", "OOl").normalized)
    }

    @Test fun plusMinusAndNegativeAreDistinct() {
        assertTrue(Trial("+/-", "±").normalized)
        assertFalse(Trial("+/-", "−").normalized)
    }

    @Test fun promptsAreFixedAndDistinct() {
        assertEquals(10, prompts.toSet().size)
        assertTrue(prompts.contains("12+7=19"))
    }
}

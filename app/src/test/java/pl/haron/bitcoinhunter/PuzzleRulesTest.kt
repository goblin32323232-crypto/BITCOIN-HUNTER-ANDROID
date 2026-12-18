package pl.haron.bitcoinhunter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigInteger

class PuzzleRulesTest {
    @Test fun acceptsKnownPuzzleAddressFormat() {
        assertTrue(PuzzleRules.isValidP2pkhAddress("1NBC8uXJy1GiJ6drkiZa1WuKn51ps7EPTv"))
    }

    @Test fun rejectsMalformedAddress() {
        assertFalse(PuzzleRules.isValidP2pkhAddress("not-a-bitcoin-address"))
    }

    @Test fun computesPuzzle71RangeSizeExactly() {
        assertEquals(BigInteger.ONE.shiftLeft(70), PuzzleRules.candidateCount(71))
    }

    @Test fun computesPuzzle160RangeSizeExactly() {
        assertEquals(BigInteger.ONE.shiftLeft(159), PuzzleRules.candidateCount(160))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsOutOfRangePuzzleNumber() {
        PuzzleRules.candidateCount(161)
    }

    @Test fun computesExactHexRangeBounds() {
        assertEquals(PuzzleRules.candidateCount(71).toString(16).padStart(64, '0'), PuzzleRules.rangeStartHex(71))
        assertEquals(BigInteger.ONE.shiftLeft(71).subtract(BigInteger.ONE).toString(16).padStart(64, '0'), PuzzleRules.rangeEndHex(71))
    }

    @Test fun distinguishesPublicKeyAndAddressOnlyTargets() {
        assertEquals("public-key", PuzzleRules.searchClass("unsolved", "02" + "a".repeat(64)))
        assertEquals("address-only", PuzzleRules.searchClass("unsolved", null))
        assertEquals("historical", PuzzleRules.searchClass("solved", null))
    }
}
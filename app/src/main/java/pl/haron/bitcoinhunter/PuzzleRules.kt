package pl.haron.bitcoinhunter

import java.math.BigInteger

object PuzzleRules {
    private val addressPattern = Regex("[13][a-km-zA-HJ-NP-Z1-9]{25,34}")

    fun isValidP2pkhAddress(address: String): Boolean =
        addressPattern.matches(address)

    fun candidateCount(bits: Int): BigInteger {
        require(bits in 1..160) { "Puzzle bits must be between 1 and 160" }
        return BigInteger.ONE.shiftLeft(bits - 1)
    }

    fun rangeStartHex(bits: Int): String = candidateCount(bits).toString(16).padStart(64, '0')

    fun rangeEndHex(bits: Int): String {
        require(bits in 1..160) { "Puzzle bits must be between 1 and 160" }
        return BigInteger.ONE.shiftLeft(bits).subtract(BigInteger.ONE).toString(16).padStart(64, '0')
    }

    fun searchClass(status: String, publicKey: String?): String = when {
        status == "solved" -> "historical"
        !publicKey.isNullOrBlank() && publicKey != "null" -> "public-key"
        else -> "address-only"
    }
}
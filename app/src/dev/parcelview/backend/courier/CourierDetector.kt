package dev.parcelview.backend.courier

import org.springframework.stereotype.Component

@Component
class CourierDetector(
    private val registry: CourierClientRegistry,
) {

    fun detect(trackingNumber: String): List<Courier> {
        val normalised = normalise(trackingNumber)
        val active = registry.supportedCouriers().toSet()
        val matches = RULES.filter { it.courier in active && it.pattern.matches(normalised) }
        val best = matches.minOfOrNull { it.confidence } ?: return emptyList()
        return matches
            .filter { it.confidence == best }
            .map { it.courier }
            .distinct()
            .sortedBy { it.id }
    }

    private enum class Confidence { STRONG, WEAK }

    private data class Rule(val courier: Courier, val pattern: Regex, val confidence: Confidence)

    companion object {
        private val SEPARATORS = Regex("[\\s-]")

        fun normalise(trackingNumber: String): String = trackingNumber.replace(SEPARATORS, "").uppercase()

        private val RULES = listOf(
            Rule(Courier.UPS, Regex("1Z[0-9A-Z]{16}"), Confidence.STRONG),
            Rule(Courier.USPS, Regex("9[2-5]\\d{20}"), Confidence.STRONG),
            Rule(Courier.USPS, Regex("[A-Z]{2}\\d{9}US"), Confidence.STRONG),
            Rule(Courier.USPS, Regex("\\d{20}"), Confidence.WEAK),
            Rule(Courier.FEDEX, Regex("\\d{12}|\\d{15}"), Confidence.STRONG),
            Rule(Courier.FEDEX, Regex("96\\d{20}"), Confidence.STRONG),
            Rule(Courier.FEDEX, Regex("\\d{20}|\\d{22}"), Confidence.WEAK),
            Rule(Courier.ONTRAC, Regex("[CD]\\d{14}"), Confidence.STRONG),
            Rule(Courier.ONTRAC, Regex("1LS\\d{12}"), Confidence.STRONG),
        )
    }
}

package com.openarruler.core.domain

import java.util.Locale

/**
 * Measurement Unit system used to display distances.
 * Completely independent of UI display language per ADR-0005 and GLOSSARY.md.
 */
enum class MeasurementUnit {
    METRIC,
    IMPERIAL,
    ;

    fun toggle(): MeasurementUnit = when (this) {
        METRIC -> IMPERIAL
        IMPERIAL -> METRIC
    }

    companion object {
        private val IMPERIAL_COUNTRY_CODES = setOf("US", "LR", "MM")

        fun defaultForCountryCode(countryCode: String): MeasurementUnit {
            val normalized = countryCode.trim().uppercase(Locale.ROOT)
            return if (normalized in IMPERIAL_COUNTRY_CODES) IMPERIAL else METRIC
        }
    }
}

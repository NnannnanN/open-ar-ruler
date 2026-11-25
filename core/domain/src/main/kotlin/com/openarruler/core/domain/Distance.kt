package com.openarruler.core.domain

@JvmInline
value class Distance(val inMeters: Float) {
    val inCentimeters: Float get() = inMeters * 100.0f
    val inInches: Float get() = inMeters / METERS_PER_INCH
    val inFeet: Float get() = inMeters / METERS_PER_FOOT

    operator fun plus(other: Distance): Distance = Distance(inMeters + other.inMeters)

    companion object {
        const val METERS_PER_INCH = 0.0254f
        const val METERS_PER_FOOT = 0.3048f

        fun fromMeters(meters: Float): Distance = Distance(meters)
        fun fromCentimeters(cm: Float): Distance = Distance(cm / 100.0f)
        fun fromInches(inches: Float): Distance = Distance(inches * METERS_PER_INCH)
        fun fromFeet(feet: Float): Distance = Distance(feet * METERS_PER_FOOT)
        val ZERO = Distance(0f)
    }
}

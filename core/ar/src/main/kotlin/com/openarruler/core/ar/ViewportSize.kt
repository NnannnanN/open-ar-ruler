package com.openarruler.core.ar

/**
 * 2D viewport dimensions in pixels.
 */
data class ViewportSize(
    val width: Int,
    val height: Int,
) {
    init {
        require(width > 0) { "Viewport width must be positive: $width" }
        require(height > 0) { "Viewport height must be positive: $height" }
    }
}

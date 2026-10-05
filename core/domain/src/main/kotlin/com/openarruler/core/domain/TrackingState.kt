package com.openarruler.core.domain

/**
 * Represents the current spatial tracking state of the AR session.
 * Aligned with GLOSSARY.md Tracking State definitions.
 */
enum class TrackingState {
    UNINITIALIZED,
    SEARCHING,
    READY,
    LOST,
}

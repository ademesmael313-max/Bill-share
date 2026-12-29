package com.hearth.core.common

import java.util.UUID

/** Generates a new UUID string for a record id. */
fun newId(): String = UUID.randomUUID().toString()

/** Current time in epoch millis. */
fun nowMillis(): Long = System.currentTimeMillis()

/**
 * Clock abstraction for testable time-dependent logic.
 * Production uses [SystemTimeProvider]; tests use a fake.
 */
fun interface TimeProvider {
    fun nowMillis(): Long
}

object SystemTimeProvider : TimeProvider {
    override fun nowMillis(): Long = System.currentTimeMillis()
}

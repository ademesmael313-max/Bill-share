package com.hearth.core.common

import javax.inject.Qualifier

/** IO dispatcher (Room, DataStore, network). */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class IoDispatcher

/** Main dispatcher (UI state updates). */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class MainDispatcher

/** Default dispatcher (CPU-bound pure logic). */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class DefaultDispatcher

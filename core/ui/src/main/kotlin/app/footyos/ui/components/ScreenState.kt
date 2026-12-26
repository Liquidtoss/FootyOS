package app.footyos.ui.components

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

/**
 * Null until the first value has loaded, so a screen waits instead of drawing made-up numbers.
 * It keeps listening after that, so a screen reopened later never starts from an old value.
 */
fun <T> Flow<T>.screenState(scope: CoroutineScope): StateFlow<T?> = stateIn(scope, SharingStarted.Lazily, null)

package app.footyos.ui.components

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * Null until the first value has loaded, so a screen waits instead of drawing made-up numbers.
 * It keeps listening after that, so a screen reopened later never starts from an old value.
 */
fun <T> Flow<T>.screenState(scope: CoroutineScope): StateFlow<T?> = stateIn(scope, SharingStarted.Lazily, null)

/** Where a read stands: still running, failed, or holding its newest value. */
sealed interface Load<out T> {
    data object Waiting : Load<Nothing>
    data object Failed : Load<Nothing>
    data class Ready<T>(val value: T) : Load<T>
}

/**
 * Like [screenState], for a read that can fail: a read that throws ends as [Load.Failed]
 * instead of taking the app down with it.
 */
fun <T> Flow<T>.loadState(scope: CoroutineScope): StateFlow<Load<T>> =
    map<T, Load<T>> { Load.Ready(it) }
        .catch { emit(Load.Failed) }
        .stateIn(scope, SharingStarted.Lazily, Load.Waiting)

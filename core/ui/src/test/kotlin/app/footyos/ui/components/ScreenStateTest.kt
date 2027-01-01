package app.footyos.ui.components

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScreenStateTest {
    private val scope = CoroutineScope(Dispatchers.Unconfined)

    @Test fun showsNothingUntilTheFirstRealValue() {
        val stored = MutableSharedFlow<Double>()
        val state = stored.screenState(scope)
        val screen = scope.launch { state.collect {} }
        assertNull(state.value)
        screen.cancel()
        scope.cancel()
    }

    @Test fun aScreenReopenedLaterStartsFromTheNewestValue() {
        val stored = MutableStateFlow(81.3)
        val state = stored.screenState(scope)
        val firstVisit = scope.launch { state.collect {} }
        assertEquals(81.3, state.value!!, 0.0)
        firstVisit.cancel()
        stored.value = 80.0
        assertEquals(80.0, state.value!!, 0.0)
        scope.cancel()
    }

    @Test fun aReadIsWaitingThenReady() {
        val stored = MutableSharedFlow<Double>()
        val state = stored.loadState(scope)
        val screen = scope.launch { state.collect {} }
        assertEquals(Load.Waiting, state.value)
        scope.launch { stored.emit(81.3) }
        assertEquals(Load.Ready(81.3), state.value)
        screen.cancel()
        scope.cancel()
    }

    @Test fun aReadThatThrowsEndsAsFailed() {
        val state = flow<Double> { error("the database is gone") }.loadState(scope)
        val screen = scope.launch { state.collect {} }
        assertEquals(Load.Failed, state.value)
        screen.cancel()
        scope.cancel()
    }

    @Test fun aReadThatFailsLaterDropsItsOldValue() {
        val state = flow {
            emit(81.3)
            error("the database is gone")
        }.loadState(scope)
        val screen = scope.launch { state.collect {} }
        assertEquals(Load.Failed, state.value)
        screen.cancel()
        scope.cancel()
    }
}

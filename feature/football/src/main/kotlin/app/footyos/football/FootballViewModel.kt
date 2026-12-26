package app.footyos.football

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.footyos.data.MatchRepository
import app.footyos.data.local.MatchEntity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn

internal class FootballViewModel(private val repository: MatchRepository) : ViewModel() {
    val matches = repository.matches.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    suspend fun saveMatch(match: MatchEntity) = repository.saveMatch(match)
}

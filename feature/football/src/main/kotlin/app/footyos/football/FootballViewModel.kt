package app.footyos.football

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.footyos.data.MatchRepository
import app.footyos.data.local.MatchEntity
import app.footyos.ui.components.screenState
import kotlinx.coroutines.launch

internal class FootballViewModel(private val repository: MatchRepository) : ViewModel() {
    val matches = repository.matches.screenState(viewModelScope)

    fun saveMatch(match: MatchEntity) {
        viewModelScope.launch { repository.saveMatch(match) }
    }
}

package app.footyos.football

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.footyos.data.MatchRepository
import app.footyos.ui.components.screenState

internal class FootballViewModel(repository: MatchRepository) : ViewModel() {
    val matches = repository.matches.screenState(viewModelScope)
}

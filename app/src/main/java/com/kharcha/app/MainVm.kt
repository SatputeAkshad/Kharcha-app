package com.kharcha.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kharcha.app.data.KharchaDb
import com.kharcha.app.data.Repo
import com.kharcha.app.data.Txn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainVm(app: Application) : AndroidViewModel(app) {
    val txns: StateFlow<List<Txn>> = KharchaDb.get(app).dao().all()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val budget = MutableStateFlow(Repo.budget(app))

    fun add(paise: Long, category: String) {
        viewModelScope.launch { Repo.add(getApplication(), paise, category) }
    }

    fun remove(t: Txn) {
        viewModelScope.launch { Repo.remove(getApplication(), t) }
    }

    fun setBudget(paise: Long) {
        budget.value = paise
        viewModelScope.launch { Repo.setBudget(getApplication(), paise) }
    }
}

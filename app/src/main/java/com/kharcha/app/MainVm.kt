package com.kharcha.app

import android.app.Application
import android.net.Uri
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kharcha.app.data.Cats
import com.kharcha.app.data.Exporter
import com.kharcha.app.data.KharchaDb
import com.kharcha.app.data.Loan
import com.kharcha.app.data.Person
import com.kharcha.app.data.Repo
import com.kharcha.app.data.Txn
import com.kharcha.app.data.Xlsx
import com.kharcha.app.sync.Auth
import com.kharcha.app.sync.AuthResult
import com.kharcha.app.sync.Cloud
import com.kharcha.app.sync.Sync
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainVm(app: Application) : AndroidViewModel(app) {
    private val db = KharchaDb.get(app)

    val txns: StateFlow<List<Txn>> = db.dao().all()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val loans: StateFlow<List<Loan>> = db.loans().all()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val budget = MutableStateFlow(Repo.budget(app))
    val customExp = MutableStateFlow(Repo.customCats(app, "exp"))
    val customInc = MutableStateFlow(Repo.customCats(app, "inc"))

    // Online backup and sync
    val syncStatus: StateFlow<Sync.Status> = Sync.status
    val authMessage = MutableStateFlow<String?>(null)
    val authBusy = MutableStateFlow(false)
    val cloudReady = MutableStateFlow(false)

    init {
        Sync.init(app)
        cloudReady.value = Cloud.configured
        Sync.schedulePeriodic(app)
        Sync.request(app) // catch up whenever the app opens
        viewModelScope.launch {
            // A download from another device may have changed the budget or categories.
            Sync.settingsTick.collect {
                budget.value = Repo.budget(app)
                customExp.value = Repo.customCats(app, "exp")
                customInc.value = Repo.customCats(app, "inc")
            }
        }
    }

    fun add(paise: Long, category: String, note: String, cash: Boolean = false) {
        viewModelScope.launch { Repo.add(getApplication(), paise, category, note.trim(), cash) }
    }

    fun setCash(paise: Long) {
        viewModelScope.launch { Repo.setCash(getApplication(), paise) }
    }

    fun withdraw(paise: Long) {
        viewModelScope.launch { Repo.withdraw(getApplication(), paise) }
    }

    fun remove(t: Txn) {
        viewModelScope.launch { Repo.remove(getApplication(), t) }
    }

    fun setBudget(paise: Long) {
        budget.value = paise
        viewModelScope.launch { Repo.setBudget(getApplication(), paise) }
    }

    fun setBalance(paise: Long) {
        viewModelScope.launch { Repo.setBalance(getApplication(), paise) }
    }

    fun lend(name: String, paise: Long, remindAfterDays: Int?) {
        viewModelScope.launch { Repo.lend(getApplication(), name, paise, remindAfterDays) }
    }

    fun split(total: Long, category: String, note: String, people: List<Person>, includeMe: Boolean, remindAfterDays: Int?, myName: String) {
        Repo.setMyName(getApplication(), myName)
        viewModelScope.launch { Repo.split(getApplication(), total, category, note.trim(), people, includeMe, remindAfterDays) }
    }

    fun received(loan: Loan) {
        viewModelScope.launch { Repo.received(getApplication(), loan) }
    }

    private fun flowFor(type: String) = if (type == "inc") customInc else customExp

    fun addCategory(type: String, raw: String) {
        val name = raw.trim().take(10)
        val builtIn = if (type == "inc") Cats.income else Cats.expense
        val f = flowFor(type)
        if (name.isEmpty() || (builtIn + f.value).any { it.equals(name, ignoreCase = true) }) return
        f.value = f.value + name
        Repo.saveCustomCats(getApplication(), type, f.value)
    }

    fun removeCategory(type: String, name: String) {
        val f = flowFor(type)
        f.value = f.value - name
        Repo.saveCustomCats(getApplication(), type, f.value)
    }

    /** Writes everything to an Excel file at [uri] (chosen by the user in the system file picker). */
    fun export(uri: Uri) {
        val app = getApplication<Application>()
        val t = txns.value
        val l = loans.value
        viewModelScope.launch(Dispatchers.IO) {
            val ok = runCatching {
                app.contentResolver.openOutputStream(uri)!!.use { Xlsx.write(it, Exporter.sheets(t, l)) }
            }.isSuccess
            withContext(Dispatchers.Main) {
                Toast.makeText(app, if (ok) "Excel file saved" else "Could not save the file", Toast.LENGTH_LONG).show()
            }
        }
    }

    // ---- Account ----

    fun signIn(email: String, password: String) = auth { Auth.signIn(getApplication(), email.trim(), password) }
    fun signUp(email: String, password: String) = auth { Auth.signUp(getApplication(), email.trim(), password) }

    private fun auth(block: () -> AuthResult) {
        viewModelScope.launch {
            authBusy.value = true
            authMessage.value = null
            val result = withContext(Dispatchers.IO) { block() }
            authMessage.value = result.message
            authBusy.value = false
            if (result.ok) Sync.afterSignIn(getApplication())
        }
    }

    /** Checks the address and key against your project, and keeps them on this phone if they work. */
    fun connect(url: String, key: String) {
        viewModelScope.launch {
            authBusy.value = true
            authMessage.value = null
            val problem = withContext(Dispatchers.IO) { Cloud.check(url, key) }
            if (problem == null) {
                Cloud.save(getApplication(), url, key)
                cloudReady.value = Cloud.configured
                authMessage.value = "Connected. Now create an account or sign in."
            } else {
                authMessage.value = problem
            }
            authBusy.value = false
        }
    }

    fun syncNow() {
        viewModelScope.launch { Sync.run(getApplication()) }
    }

    fun signOut() {
        Sync.signOut(getApplication())
        authMessage.value = null
    }
}

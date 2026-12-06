package com.dmroute.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dmroute.data.Repository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class MainViewModel(app: Application) : AndroidViewModel(app) {
    val repo = Repository(app)
    val query = MutableStateFlow("")
    val villageId = MutableStateFlow(0)
    val syncMsg = MutableStateFlow("")

    private fun <T> Flow<T>.state(init: T) =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), init)

    val villages = repo.villages().state(emptyList())
    @OptIn(ExperimentalCoroutinesApi::class)
    val recipients = combine(villageId, query) { v, q -> v to q.trim() }
        .flatMapLatest { (v, q) -> repo.recipients(v, q) }.state(emptyList())
    val total = repo.totalRecipients().state(0)
    val villageCount = repo.totalVillages().state(0)

    fun recipient(id: Int) = repo.recipient(id)
    fun setVisited(id: Int, done: Boolean) { viewModelScope.launch { repo.setVisited(id, done) } }
    fun saveToken(t: String) { repo.prefs.token = t.trim() }
    fun sync() {
        viewModelScope.launch {
            syncMsg.value = if (repo.sync().isSuccess) "Sinkronisasi berhasil"
            else "Gagal. Periksa token dan internet."
        }
    }
    init { if (repo.prefs.token.isNotEmpty()) sync() }
}
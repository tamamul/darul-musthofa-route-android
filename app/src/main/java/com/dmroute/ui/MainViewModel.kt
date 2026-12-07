package com.dmroute.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dmroute.data.RecipientIn
import com.dmroute.data.Repository
import com.dmroute.data.errMsg
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class MainViewModel(app: Application) : AndroidViewModel(app) {
    val repo = Repository(app)
    val query = MutableStateFlow("")
    val villageId = MutableStateFlow(0)
    val syncMsg = MutableStateFlow("")
    val unlocked = MutableStateFlow(false)
    val adminMsg = MutableStateFlow("")

    private fun <T> Flow<T>.state(init: T) =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), init)

    val villages = repo.villages().state(emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val recipients = combine(villageId, query) { v, q -> v to q.trim() }
        .flatMapLatest { (v, q) -> repo.recipients(v, q) }.state(emptyList())

    val total = repo.totalRecipients().state(0)
    val done = repo.totalDone().state(0)
    val villageCount = repo.totalVillages().state(0)

    fun recipient(id: Int) = repo.recipient(id)
    fun setVisited(id: Int, done: Boolean) { viewModelScope.launch { repo.setVisited(id, done) } }

    fun sync() {
        viewModelScope.launch {
            syncMsg.value = if (repo.sync().isSuccess) "Sinkronisasi berhasil" else "Gagal. Periksa internet."
        }
    }

    fun unlock(pin: String) {
        viewModelScope.launch {
            adminMsg.value = ""
            repo.checkPin(pin).onSuccess { unlocked.value = true }.onFailure { adminMsg.value = errMsg(it) }
        }
    }
    fun lock() { repo.lock(); unlocked.value = false; adminMsg.value = "" }

    private fun act(ok: String, f: suspend () -> Result<Unit>) {
        viewModelScope.launch { adminMsg.value = f().fold({ ok }, { errMsg(it) }) }
    }
    fun addVillage(n: String) = act("Desa ditambahkan") { repo.addVillage(n) }
    fun editVillage(id: Int, n: String) = act("Desa diubah") { repo.editVillage(id, n) }
    fun delVillage(id: Int) = act("Desa dihapus") { repo.delVillage(id) }
    fun addRecipient(b: RecipientIn) = act("Tujuan ditambahkan") { repo.addRecipient(b) }
    fun editRecipient(id: Int, b: RecipientIn) = act("Tujuan diubah") { repo.editRecipient(id, b) }
    fun delRecipient(id: Int) = act("Tujuan dihapus") { repo.delRecipient(id) }
    fun changePin(p: String) = act("PIN diubah") { repo.changePin(p) }

    fun backup(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val r = runCatching {
                getApplication<Application>().contentResolver.openOutputStream(uri)!!
                    .use { it.write(repo.backupJson().toByteArray()) }
            }
            adminMsg.value = if (r.isSuccess) "Backup tersimpan" else "Backup gagal"
        }
    }
    fun restore(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val r = runCatching {
                repo.restoreJson(
                    getApplication<Application>().contentResolver.openInputStream(uri)!!
                        .bufferedReader().use { it.readText() }
                )
            }
            adminMsg.value = if (r.isSuccess) "Pemulihan selesai" else "File backup tidak valid"
            if (r.isSuccess) repo.sync()
        }
    }

    init { sync() }
}
package com.dmroute.data

import android.content.Context
import androidx.room.withTransaction
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*

class Repository(c: Context) {
    val prefs = Prefs(c)
    private val db = AppDb.get(c)
    private val dao = db.dao()
    private val api = Net.api(prefs)

    fun villages() = dao.villages()
    fun recipients(vid: Int, q: String) = dao.recipients(vid, q)
    fun recipient(id: Int) = dao.recipient(id)
    fun totalRecipients() = dao.totalRecipients()
    fun totalVillages() = dao.totalVillages()
    fun totalDone() = dao.totalDone()

    private fun now() = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        .apply { timeZone = TimeZone.getTimeZone("Asia/Jakarta") }.format(Date())

    suspend fun setVisited(id: Int, done: Boolean) {
        dao.upsertVisit(VisitEntity(id, done, now(), synced = false))
        runCatching { pushVisits() }
    }

    private suspend fun pushVisits() {
        for (v in dao.unsynced()) {
            api.postVisit(VisitDto(v.recipientId, if (v.done) "done" else "pending", v.visitedAt))
            dao.upsertVisit(v.copy(synced = true))
        }
    }

    suspend fun sync(): Result<Unit> = runCatching {
        runCatching { pushVisits() }
        val r = api.sync(prefs.since)
        db.withTransaction {
            dao.upsertVillages(r.villages.filter { it.deleted_at == null }.map { VillageEntity(it.id, it.name) })
            dao.delVillages(r.villages.filter { it.deleted_at != null }.map { it.id })
            dao.upsertRecipients(r.recipients.filter { it.deleted_at == null }.map {
                RecipientEntity(it.id, it.village_id, it.name, it.address, it.latitude, it.longitude, it.note)
            })
            dao.delRecipients(r.recipients.filter { it.deleted_at != null }.map { it.id })
            for (v in r.visits) {
                val local = dao.visit(v.recipient_id)
                if (local == null || local.synced)
                    dao.upsertVisit(VisitEntity(v.recipient_id, v.status == "done", v.visited_at, true))
            }
        }
        prefs.since = r.server_time
    }

    // ---- Admin (token admin + PIN dipakai otomatis saat Net.pin terisi) ----
    suspend fun checkPin(pin: String): Result<Unit> {
        Net.pin = pin
        return runCatching { api.check() }.onFailure { Net.pin = "" }
    }
    fun lock() { Net.pin = "" }

    private suspend fun admin(block: suspend () -> Unit): Result<Unit> =
        runCatching { block() }.onSuccess { sync() }

    suspend fun addVillage(n: String) = admin { api.addVillage(NameDto(n)) }
    suspend fun editVillage(id: Int, n: String) = admin { api.editVillage(id, NameDto(n)) }
    suspend fun delVillage(id: Int) = admin { api.delVillage(id) }
    suspend fun addRecipient(b: RecipientIn) = admin { api.addRecipient(b) }
    suspend fun editRecipient(id: Int, b: RecipientIn) = admin { api.editRecipient(id, b) }
    suspend fun delRecipient(id: Int) = admin { api.delRecipient(id) }
    suspend fun changePin(p: String): Result<Unit> =
        runCatching { api.changePin(PinDto(p)) }.onSuccess { Net.pin = p }

    // ---- Backup & pulihkan ----
    suspend fun backupJson(): String = JSONObject().apply {
        put("villages", JSONArray(dao.allVillages().map { JSONObject().put("id", it.id).put("name", it.name) }))
        put("recipients", JSONArray(dao.allRecipients().map {
            JSONObject().put("id", it.id).put("villageId", it.villageId).put("name", it.name)
                .put("address", it.address).put("lat", it.latitude).put("lng", it.longitude)
                .put("note", it.note ?: "")
        }))
        put("visits", JSONArray(dao.allVisits().map {
            JSONObject().put("id", it.recipientId).put("done", it.done).put("at", it.visitedAt)
        }))
    }.toString()

    private fun JSONArray.objs() = (0 until length()).map { getJSONObject(it) }

    suspend fun restoreJson(s: String) {
        val o = JSONObject(s)
        db.withTransaction {
            dao.upsertVillages(o.getJSONArray("villages").objs().map {
                VillageEntity(it.getInt("id"), it.getString("name"))
            })
            dao.upsertRecipients(o.getJSONArray("recipients").objs().map {
                RecipientEntity(
                    it.getInt("id"), it.getInt("villageId"), it.getString("name"),
                    it.getString("address"), it.getDouble("lat"), it.getDouble("lng"),
                    it.getString("note").ifEmpty { null }
                )
            })
            o.getJSONArray("visits").objs().forEach {
                dao.upsertVisit(VisitEntity(it.getInt("id"), it.getBoolean("done"), it.getString("at"), synced = false))
            }
        }
    }
}
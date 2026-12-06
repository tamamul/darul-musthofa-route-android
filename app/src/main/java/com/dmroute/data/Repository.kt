package com.dmroute.data

import android.content.Context
import androidx.room.withTransaction
import java.text.SimpleDateFormat
import java.util.*

class Repository(c: Context) {
    val prefs = Prefs(c)
    private val db = AppDb.get(c)
    private val dao = db.dao()
    private val api get() = Net.api(prefs)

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
        pushVisits()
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
}
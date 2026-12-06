package com.dmroute.data

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "villages")
data class VillageEntity(@PrimaryKey val id: Int, val name: String)

@Entity(tableName = "recipients", indices = [Index("villageId"), Index("name")])
data class RecipientEntity(
    @PrimaryKey val id: Int, val villageId: Int, val name: String,
    val address: String, val latitude: Double, val longitude: Double, val note: String?
)

@Entity(tableName = "visits")
data class VisitEntity(
    @PrimaryKey val recipientId: Int, val done: Boolean,
    val visitedAt: String, val synced: Boolean
)

data class RecipientRow(
    val id: Int, val villageId: Int, val name: String, val address: String,
    val latitude: Double, val longitude: Double, val note: String?, val done: Boolean
)

@Dao
interface AppDao {
    @Query("SELECT * FROM villages ORDER BY name")
    fun villages(): Flow<List<VillageEntity>>

    @Query("""SELECT r.id,r.villageId,r.name,r.address,r.latitude,r.longitude,r.note,
        COALESCE(v.done,0) AS done FROM recipients r
        LEFT JOIN visits v ON v.recipientId=r.id
        WHERE (:vid=0 OR r.villageId=:vid)
        AND (r.name LIKE '%'||:q||'%' OR r.address LIKE '%'||:q||'%')
        ORDER BY r.name""")
    fun recipients(vid: Int, q: String): Flow<List<RecipientRow>>

    @Query("""SELECT r.id,r.villageId,r.name,r.address,r.latitude,r.longitude,r.note,
        COALESCE(v.done,0) AS done FROM recipients r
        LEFT JOIN visits v ON v.recipientId=r.id WHERE r.id=:id""")
    fun recipient(id: Int): Flow<RecipientRow?>

    @Query("SELECT COUNT(*) FROM recipients") fun totalRecipients(): Flow<Int>
    @Query("SELECT COUNT(*) FROM villages") fun totalVillages(): Flow<Int>
    @Query("SELECT COUNT(*) FROM visits WHERE done=1") fun totalDone(): Flow<Int>

    @Query("SELECT * FROM visits WHERE recipientId=:id") suspend fun visit(id: Int): VisitEntity?
    @Query("SELECT * FROM visits WHERE synced=0") suspend fun unsynced(): List<VisitEntity>

    @Query("SELECT * FROM villages") suspend fun allVillages(): List<VillageEntity>
    @Query("SELECT * FROM recipients") suspend fun allRecipients(): List<RecipientEntity>
    @Query("SELECT * FROM visits") suspend fun allVisits(): List<VisitEntity>

    @Upsert suspend fun upsertVillages(l: List<VillageEntity>)
    @Upsert suspend fun upsertRecipients(l: List<RecipientEntity>)
    @Upsert suspend fun upsertVisit(v: VisitEntity)
    @Query("DELETE FROM villages WHERE id IN (:ids)") suspend fun delVillages(ids: List<Int>)
    @Query("DELETE FROM recipients WHERE id IN (:ids)") suspend fun delRecipients(ids: List<Int>)
}

@Database(
    entities = [VillageEntity::class, RecipientEntity::class, VisitEntity::class],
    version = 1, exportSchema = false
)
abstract class AppDb : RoomDatabase() {
    abstract fun dao(): AppDao
    companion object {
        @Volatile private var i: AppDb? = null
        fun get(c: Context): AppDb = i ?: synchronized(this) {
            Room.databaseBuilder(c.applicationContext, AppDb::class.java, "dmroute.db")
                .build().also { i = it }
        }
    }
}
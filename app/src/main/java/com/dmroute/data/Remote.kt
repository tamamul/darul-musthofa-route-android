package com.dmroute.data

import android.content.Context
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import kotlinx.serialization.*
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.http.*

@Serializable data class VillageDto(val id: Int, val name: String, val deleted_at: String? = null)
@Serializable data class RecipientDto(
    val id: Int, val village_id: Int, val name: String, val address: String,
    val latitude: Double, val longitude: Double, val note: String? = null,
    val deleted_at: String? = null
)
@Serializable data class VisitDto(val recipient_id: Int, val status: String, val visited_at: String)
@Serializable data class SyncDto(
    val server_time: String, val villages: List<VillageDto>,
    val recipients: List<RecipientDto>, val visits: List<VisitDto>
)

interface Api {
    @GET("sync") suspend fun sync(@Query("since") since: String): SyncDto
    @POST("visits") suspend fun postVisit(@Body v: VisitDto)
}

class Prefs(c: Context) {
    private val sp = c.getSharedPreferences("dm", Context.MODE_PRIVATE)
    var token: String get() = sp.getString("token", "") ?: ""; set(v) = sp.edit().putString("token", v).apply()
    var since: String get() = sp.getString("since", "1970-01-01 00:00:00")!!; set(v) = sp.edit().putString("since", v).apply()
}

object Net {
    const val BASE = "https://route.marsa9.com/"
    fun api(p: Prefs): Api {
        val http = OkHttpClient.Builder().addInterceptor { ch ->
            ch.proceed(ch.request().newBuilder().header("Authorization", "Bearer ${p.token}").build())
        }.build()
        return Retrofit.Builder().baseUrl(BASE).client(http)
            .addConverterFactory(Json { ignoreUnknownKeys = true }
                .asConverterFactory("application/json".toMediaType()))
            .build().create(Api::class.java)
    }
}
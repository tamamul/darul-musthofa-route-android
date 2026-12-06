package com.dmroute.data

import android.content.Context
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.http.*

// Server mengirim koordinat sebagai teks ("-7.69"); serializer ini menerima teks maupun angka.
object LenientDouble : KSerializer<Double> {
    override val descriptor = PrimitiveSerialDescriptor("LenientDouble", PrimitiveKind.DOUBLE)
    override fun deserialize(decoder: Decoder): Double =
        (decoder as JsonDecoder).decodeJsonElement().jsonPrimitive.content.toDouble()
    override fun serialize(encoder: Encoder, value: Double) = encoder.encodeDouble(value)
}

@Serializable data class VillageDto(val id: Int, val name: String, val deleted_at: String? = null)
@Serializable data class RecipientDto(
    val id: Int, val village_id: Int, val name: String, val address: String,
    @Serializable(with = LenientDouble::class) val latitude: Double,
    @Serializable(with = LenientDouble::class) val longitude: Double,
    val note: String? = null, val deleted_at: String? = null
)
@Serializable data class VisitDto(val recipient_id: Int, val status: String, val visited_at: String)
@Serializable data class SyncDto(
    val server_time: String, val villages: List<VillageDto>,
    val recipients: List<RecipientDto>, val visits: List<VisitDto>
)
@Serializable data class NameDto(val name: String)
@Serializable data class PinDto(val new_pin: String)
@Serializable data class RecipientIn(
    val village_id: Int, val name: String, val address: String,
    val latitude: Double, val longitude: Double, val note: String? = null
)

fun errMsg(e: Throwable): String = when (e) {
    is HttpException -> Regex("\"error\":\"([^\"]+)\"")
        .find(e.response()?.errorBody()?.string() ?: "")?.groupValues?.get(1)
        ?: "Gagal (${e.code()})"
    else -> "Tidak ada koneksi"
}

interface Api {
    @GET("sync") suspend fun sync(@Query("since") since: String): SyncDto
    @POST("visits") suspend fun postVisit(@Body v: VisitDto)
    @GET("auth/check") suspend fun check()
    @POST("villages") suspend fun addVillage(@Body b: NameDto)
    @PUT("villages/{id}") suspend fun editVillage(@Path("id") id: Int, @Body b: NameDto)
    @DELETE("villages/{id}") suspend fun delVillage(@Path("id") id: Int)
    @POST("recipients") suspend fun addRecipient(@Body b: RecipientIn)
    @PUT("recipients/{id}") suspend fun editRecipient(@Path("id") id: Int, @Body b: RecipientIn)
    @DELETE("recipients/{id}") suspend fun delRecipient(@Path("id") id: Int)
    @PUT("settings/pin") suspend fun changePin(@Body b: PinDto)
}

class Prefs(c: Context) {
    private val sp = c.getSharedPreferences("dm", Context.MODE_PRIVATE)
    var since: String
        get() = sp.getString("since", "1970-01-01 00:00:00")!!
        set(v) = sp.edit().putString("since", v).apply()
}

object Net {
    const val BASE = "https://route.marsa9.com/"
    @Volatile var pin = ""   // hanya di memori; kosong = mode petugas

    fun api(@Suppress("UNUSED_PARAMETER") p: Prefs): Api {
        val http = OkHttpClient.Builder().addInterceptor { ch ->
            val tok = if (pin.isNotEmpty()) Config.ADMIN_TOKEN else Config.OFFICER_TOKEN
            val b = ch.request().newBuilder().header("Authorization", "Bearer $tok")
            if (pin.isNotEmpty()) b.header("X-Pin", pin)
            ch.proceed(b.build())
        }.build()
        return Retrofit.Builder().baseUrl(BASE).client(http)
            .addConverterFactory(
                Json { ignoreUnknownKeys = true; isLenient = true }
                    .asConverterFactory("application/json".toMediaType())
            )
            .build().create(Api::class.java)
    }
}
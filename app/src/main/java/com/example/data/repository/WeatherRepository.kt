package com.example.data.repository

import android.util.Log
import com.example.data.model.WeatherSnapshot
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CancellationException
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

private const val TAG = "WeatherRepository"

@JsonClass(generateAdapter = true)
data class GeocodingResponse(
    val results: List<GeocodingResult>? = null
)

@JsonClass(generateAdapter = true)
data class GeocodingResult(
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val country: String? = null
)

@JsonClass(generateAdapter = true)
data class OpenMeteoResponse(
    val current: CurrentWeatherDto? = null,
    val daily: DailyWeatherDto? = null
)

@JsonClass(generateAdapter = true)
data class CurrentWeatherDto(
    @Json(name = "temperature_2m") val temperatureC: Double = 0.0,
    @Json(name = "apparent_temperature") val feelsLikeC: Double = 0.0,
    @Json(name = "relative_humidity_2m") val humidity: Int = 0,
    @Json(name = "weather_code") val weatherCode: Int = 0,
    @Json(name = "wind_speed_10m") val windSpeedKmh: Double = 0.0,
    @Json(name = "is_day") val isDay: Int = 1
)

@JsonClass(generateAdapter = true)
data class DailyWeatherDto(
    @Json(name = "temperature_2m_max") val maxTemps: List<Double>? = null,
    @Json(name = "temperature_2m_min") val minTemps: List<Double>? = null
)

interface GeocodingApi {
    @GET("v1/search")
    suspend fun searchCity(
        @Query("name") name: String,
        @Query("count") count: Int = 1,
        @Query("language") language: String = "en",
        @Query("format") format: String = "json"
    ): GeocodingResponse
}

interface WeatherApi {
    @GET("v1/forecast")
    suspend fun getWeather(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("current") current: String = "temperature_2m,relative_humidity_2m,apparent_temperature,is_day,weather_code,wind_speed_10m",
        @Query("daily") daily: String = "temperature_2m_max,temperature_2m_min",
        @Query("timezone") timezone: String = "auto"
    ): OpenMeteoResponse
}

class WeatherRepository {
    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val okHttp = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    private val geocodingApi: GeocodingApi = Retrofit.Builder()
        .baseUrl("https://geocoding-api.open-meteo.com/")
        .client(okHttp)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(GeocodingApi::class.java)

    private val weatherApi: WeatherApi = Retrofit.Builder()
        .baseUrl("https://api.open-meteo.com/")
        .client(okHttp)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(WeatherApi::class.java)

    suspend fun fetchWeatherForCity(cityName: String): Result<WeatherSnapshot> {
        return try {
            val cleanCity = cityName.trim().ifBlank { "New Delhi" }
            val geo = geocodingApi.searchCity(cleanCity).results?.firstOrNull()
                ?: return Result.failure(IllegalArgumentException("City '$cleanCity' not found."))
            val weather = fetchByCoords(geo.latitude, geo.longitude, geo.name)
            weather
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed weather lookup for city=$cityName", e)
            Result.failure(e)
        }
    }

    suspend fun fetchByCoords(
        latitude: Double,
        longitude: Double,
        label: String = "Local Weather"
    ): Result<WeatherSnapshot> {
        return try {
            val res = weatherApi.getWeather(latitude, longitude)
            val cur = res.current ?: return Result.failure(IllegalStateException("Weather payload empty."))
            val high = res.daily?.maxTemps?.firstOrNull() ?: cur.temperatureC
            val low = res.daily?.minTemps?.firstOrNull() ?: cur.temperatureC
            Result.success(
                WeatherSnapshot(
                    city = label,
                    temperatureC = cur.temperatureC,
                    feelsLikeC = cur.feelsLikeC,
                    humidityPercent = cur.humidity,
                    windKmh = cur.windSpeedKmh,
                    conditionLabel = decodeWmoCode(cur.weatherCode),
                    weatherCode = cur.weatherCode,
                    isDay = cur.isDay == 1,
                    highC = high,
                    lowC = low,
                    updatedAtMs = System.currentTimeMillis()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed weather fetch for lat=$latitude lon=$longitude", e)
            Result.failure(e)
        }
    }

    private fun decodeWmoCode(code: Int): String = when (code) {
        0 -> "Clear Sky"
        1 -> "Mainly Clear"
        2 -> "Partly Cloudy"
        3 -> "Overcast"
        45, 48 -> "Foggy"
        51, 53, 55 -> "Light Drizzle"
        56, 57 -> "Freezing Drizzle"
        61, 63, 65 -> "Rain"
        66, 67 -> "Freezing Rain"
        71, 73, 75, 77 -> "Snow"
        80, 81, 82 -> "Rain Showers"
        85, 86 -> "Snow Showers"
        95 -> "Thunderstorm"
        96, 99 -> "Thunderstorm & Hail"
        else -> "Clear"
    }
}

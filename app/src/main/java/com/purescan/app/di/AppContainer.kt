package com.purescan.app.di

import android.content.Context
import com.purescan.app.data.auth.SecureKeyStorage
import com.purescan.app.data.auth.SessionManager
import com.purescan.app.data.local.PureScanDatabase
import com.purescan.app.data.local.SeedDataLoader
import com.purescan.app.data.remote.AiNutritionistClient
import com.purescan.app.data.remote.OpenFoodFactsApi
import com.purescan.app.data.repository.PureScanRepository
import com.purescan.app.domain.scoring.HealthScoreEngine
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

class AppContainer(context: Context) {

    val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
    }

    private val okHttpClient: OkHttpClient by lazy {
        val logger = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val req = chain.request().newBuilder()
                    .header("User-Agent", "PureScan-Android/1.0 (CourseDesign)")
                    .build()
                chain.proceed(req)
            }
            .addInterceptor(logger)
            .build()
    }

    private val openFoodFactsApi: OpenFoodFactsApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://world.openfoodfacts.org/")
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(OpenFoodFactsApi::class.java)
    }

    private val aiNutritionistClient: AiNutritionistClient by lazy {
        AiNutritionistClient(okHttpClient = okHttpClient, json = json)
    }

    val database: PureScanDatabase by lazy {
        PureScanDatabase.getInstance(context)
    }

    private val seedDataLoader: SeedDataLoader by lazy {
        SeedDataLoader(context = context, database = database, json = json)
    }

    val scoreEngine: HealthScoreEngine by lazy {
        HealthScoreEngine()
    }

    val sessionManager: SessionManager by lazy {
        SessionManager(context.applicationContext)
    }

    val secureKeyStorage: SecureKeyStorage by lazy {
        SecureKeyStorage(context.applicationContext)
    }

    val repository: PureScanRepository by lazy {
        PureScanRepository(
            database = database,
            seedDataLoader = seedDataLoader,
            sessionManager = sessionManager,
            secureKeyStorage = secureKeyStorage,
            openFoodFactsApi = openFoodFactsApi,
            aiNutritionistClient = aiNutritionistClient,
            scoreEngine = scoreEngine,
            json = json
        )
    }
}

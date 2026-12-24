package com.example.hotel.data.remote

import com.example.hotel.BuildConfig
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

object NetworkModule {
    private const val BASE_URL = "https://burgers-hub.p.rapidapi.com/burgers/"

    /**
     * Used by Glide for image downloads (see MyAppGlideModule).
     * Deliberately has NO RapidAPI headers, so the API key is never sent to image hosts.
     */
    val imageClient: OkHttpClient by lazy { OkHttpClient.Builder().build() }

    private val apiKeyInterceptor = Interceptor { chain ->
        chain.proceed(
            chain.request().newBuilder()
                .addHeader("X-RapidAPI-Key", BuildConfig.RAPIDAPI_KEY)
                .addHeader("X-RapidAPI-Host", "burgers-hub.p.rapidapi.com")
                .build(),
        )
    }

    /** Same Retrofit + OkHttp stack as before. */
    private val apiClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .addInterceptor(apiKeyInterceptor)
            .apply {
                if (BuildConfig.DEBUG) {
                    addInterceptor(
                        HttpLoggingInterceptor().apply {
                            level = HttpLoggingInterceptor.Level.BASIC
                            redactHeader("X-RapidAPI-Key")
                        },
                    )
                }
            }
            .build()
    }

    val burgerApi: BurgerApi by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(apiClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(BurgerApi::class.java)
    }
}

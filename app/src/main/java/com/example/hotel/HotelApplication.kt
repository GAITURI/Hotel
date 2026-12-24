package com.example.hotel

import android.app.Application
import com.example.hotel.di.AppContainer

class HotelApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

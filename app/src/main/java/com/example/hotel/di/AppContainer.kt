package com.example.hotel.di

import android.content.Context
import com.example.hotel.data.firebase.FirebaseAuthRepository
import com.example.hotel.data.firebase.FirebaseOrderRepository
import com.example.hotel.data.remote.NetworkModule
import com.example.hotel.data.remote.RetrofitBurgerRepository
import com.example.hotel.domain.AppDependencies
import com.example.hotel.platform.AndroidConnectivityChecker

/** Manual DI: wires the Android adapters into the ports the shared UI depends on. */
class AppContainer(context: Context) {
    val dependencies = AppDependencies(
        burgers = RetrofitBurgerRepository(NetworkModule.burgerApi),
        auth = FirebaseAuthRepository(),
        orders = FirebaseOrderRepository(),
        connectivity = AndroidConnectivityChecker(context.applicationContext),
    )
}

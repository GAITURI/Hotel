package com.example.hotel.platform

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.hotel.domain.ConnectivityChecker

class AndroidConnectivityChecker(context: Context) : ConnectivityChecker {
    private val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    override fun isOnline(): Boolean {
        val caps = cm.getNetworkCapabilities(cm.activeNetwork ?: return false) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}

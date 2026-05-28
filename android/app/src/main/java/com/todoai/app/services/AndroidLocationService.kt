package com.todoai.app.services

import android.annotation.SuppressLint
import android.content.Context
import com.google.android.gms.location.LocationServices
import com.todoai.app.model.GeoPoint
import kotlinx.coroutines.tasks.await

class AndroidLocationService(context: Context) {
    private val fusedLocationClient = LocationServices.getFusedLocationProviderClient(context)

    @SuppressLint("MissingPermission")
    suspend fun currentLocation(): GeoPoint? =
        runCatching {
            fusedLocationClient.lastLocation.await()?.let {
                GeoPoint(latitude = it.latitude, longitude = it.longitude)
            }
        }.getOrNull()
}


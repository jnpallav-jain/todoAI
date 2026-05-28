package com.todoai.app.model

data class NearbyPlace(
    val name: String,
    val address: String,
    val distanceMeters: Double,
    val latitude: Double,
    val longitude: Double
)

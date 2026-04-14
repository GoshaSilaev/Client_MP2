package com.example.myapplication.data.remote

import com.google.gson.annotations.SerializedName

data class OpenMeteoResponse(
    @SerializedName("latitude") val latitude: Double,
    @SerializedName("longitude") val longitude: Double,
    @SerializedName("hourly") val hourly: HourlyData?
)

data class HourlyData(
    @SerializedName("time") val time: List<String>?,
    @SerializedName("temperature_2m") val temperature2m: List<Double>?,
    @SerializedName("relative_humidity_2m") val relativeHumidity2m: List<Double>?,
    @SerializedName("precipitation_probability") val precipitationProbability: List<Int>?,
    @SerializedName("wind_speed_10m") val windSpeed10m: List<Double>?,
    @SerializedName("wind_direction_10m") val windDirection10m: List<Int>?,
    @SerializedName("surface_pressure") val surfacePressure: List<Double>?
)

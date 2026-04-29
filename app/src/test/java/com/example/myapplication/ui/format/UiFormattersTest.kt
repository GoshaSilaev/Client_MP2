package com.example.myapplication.ui.format

import com.example.myapplication.model.RouteType
import com.example.myapplication.model.WeatherConditionStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class UiFormattersTest {

    @Test
    fun `format temperature uses celsius by default`() {
        assertEquals("10.0 °C", formatTemperature(10.0, useImperialUnits = false))
    }

    @Test
    fun `format temperature converts to fahrenheit`() {
        assertEquals("50.0 °F", formatTemperature(10.0, useImperialUnits = true))
    }

    @Test
    fun `format wind converts to mph`() {
        assertEquals("22.4 mph", formatWindSpeed(10.0, useImperialUnits = true))
    }

    @Test
    fun `nullable weather values show no data`() {
        assertEquals("Нет данных", formatTemperature(null, useImperialUnits = false))
        assertEquals("Нет данных", formatWindSpeed(null, useImperialUnits = false))
        assertEquals("Нет данных", formatPressure(null))
        assertEquals("Нет данных", formatPercent(null))
    }

    @Test
    fun `route type label stays user friendly`() {
        assertEquals("Пеший / автономный", RouteType.HIKING.displayLabel())
        assertEquals("Водный", RouteType.WATER.displayLabel())
    }

    @Test
    fun `weather status label stays consistent`() {
        assertEquals("Благоприятно", WeatherConditionStatus.FAVORABLE.displayLabel())
        assertEquals("Нужно внимание", WeatherConditionStatus.ATTENTION.displayLabel())
        assertEquals("Опасно", WeatherConditionStatus.DANGEROUS.displayLabel())
    }
}

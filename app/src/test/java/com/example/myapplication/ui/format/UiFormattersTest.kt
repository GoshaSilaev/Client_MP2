package com.example.myapplication.ui.format

import com.example.myapplication.model.RouteType
import com.example.myapplication.model.WeatherConditionStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class UiFormattersTest {

    @Test
    fun `format temperature uses celsius`() {
        assertEquals("10,0 °C", formatTemperature(10.0))
    }

    @Test
    fun `format wind uses meters per second`() {
        assertEquals("10,0 м/с", formatWindSpeed(10.0))
    }

    @Test
    fun `format pressure uses millimeters of mercury`() {
        assertEquals("760 мм рт. ст.", formatPressure(1013.25))
    }

    @Test
    fun `nullable weather values show no data`() {
        assertEquals("Нет данных", formatTemperature(null))
        assertEquals("Нет данных", formatWindSpeed(null))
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

package com.example.myapplication.data.mock

enum class MockForecastMode(
    val storageValue: String,
    val title: String
) {
    AUTO(
        storageValue = "auto",
        title = "Авто"
    ),
    NORMAL(
        storageValue = "normal",
        title = "Норма"
    ),
    ATTENTION(
        storageValue = "attention",
        title = "Внимание"
    ),
    DANGEROUS(
        storageValue = "dangerous",
        title = "Опасно"
    ),
    MISSING_PARAMS(
        storageValue = "missing_params",
        title = "Без части данных"
    ),
    EMPTY(
        storageValue = "empty",
        title = "Пусто"
    ),
    ERROR(
        storageValue = "error",
        title = "Ошибка"
    );

    fun toScenarioOverride(): MockForecastScenario? = when (this) {
        AUTO -> null
        NORMAL -> MockForecastScenario.NORMAL
        ATTENTION -> MockForecastScenario.ATTENTION
        DANGEROUS -> MockForecastScenario.DANGEROUS
        MISSING_PARAMS -> MockForecastScenario.MISSING_PARAMS
        EMPTY -> MockForecastScenario.EMPTY
        ERROR -> MockForecastScenario.ERROR
    }

    companion object {
        fun fromStorage(value: String?): MockForecastMode {
            return entries.firstOrNull { mode -> mode.storageValue == value } ?: AUTO
        }
    }
}

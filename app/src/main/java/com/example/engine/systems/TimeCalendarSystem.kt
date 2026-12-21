package com.example.engine.systems

import com.example.data.model.CalendarState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class AtmosphereLighting(
    val skyTopR: Float, val skyTopG: Float, val skyTopB: Float,
    val skyHorizonR: Float, val skyHorizonG: Float, val skyHorizonB: Float,
    val fogR: Float, val fogG: Float, val fogB: Float,
    val sunDirX: Float, val sunDirY: Float, val sunDirZ: Float,
    val sunR: Float, val sunG: Float, val sunB: Float,
    val ambientR: Float, val ambientG: Float, val ambientB: Float,
    val nightFactor: Float, // 0 = full day, 1 = full night
    val lampIntensity: Float
)

object TimeCalendarSystem {

    // 1 real second = ~2.0 in-game minutes -> ~12 real minutes per full 24h day (longer, relaxing!)
    const val GAME_HOURS_PER_REAL_SECOND = 0.032f

    fun advance(state: CalendarState, dtSeconds: Float): Pair<CalendarState, Boolean> {
        var hour = state.hour + dtSeconds * GAME_HOURS_PER_REAL_SECOND
        var day = state.day
        var month = state.month
        var year = state.year
        var dow = state.dayOfWeekIndex
        var totalDays = state.totalDaysElapsed
        var dayChanged = false

        while (hour >= 24f) {
            hour -= 24f
            day += 1
            dow = (dow + 1) % 7
            totalDays += 1
            dayChanged = true
            if (day > 30) {
                day = 1
                month += 1
                if (month > 12) {
                    month = 1
                    year += 1
                }
            }
        }
        return state.copy(
            day = day,
            month = month,
            year = year,
            dayOfWeekIndex = dow,
            hour = hour,
            totalDaysElapsed = totalDays
        ) to dayChanged
    }

    fun skipToMorning(state: CalendarState): CalendarState {
        val nextDay = if (state.hour >= 6f) state.day + 1 else state.day
        var day = nextDay
        var month = state.month
        var year = state.year
        var dow = if (state.hour >= 6f) (state.dayOfWeekIndex + 1) % 7 else state.dayOfWeekIndex
        val total = if (state.hour >= 6f) state.totalDaysElapsed + 1 else state.totalDaysElapsed
        if (day > 30) {
            day = 1
            month += 1
            if (month > 12) {
                month = 1
                year += 1
            }
        }
        return state.copy(
            day = day, month = month, year = year,
            dayOfWeekIndex = dow, hour = 7.5f, totalDaysElapsed = total
        )
    }

    private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t.coerceIn(0f, 1f)

    fun computeAtmosphere(hour: Float): AtmosphereLighting {
        val h = hour.mod(24f)
        // Sun arc across east -> zenith -> west
        val sunAngle = ((h - 6f) / 12f) * PI.toFloat()
        val sunY = sin(sunAngle)
        val sunX = cos(sunAngle) * 0.85f
        val sunZ = -0.35f

        val nightFactor = when {
            h < 5.0f || h > 20.0f -> 1f
            h in 5.0f..7.0f -> 1f - (h - 5.0f) / 2.0f
            h in 18.0f..20.0f -> (h - 18.0f) / 2.0f
            else -> 0f
        }
        val goldenFactor = when {
            h in 5.5f..8.0f -> 1f - kotlin.math.abs(h - 6.7f) / 1.3f
            h in 16.0f..19.0f -> 1f - kotlin.math.abs(h - 17.5f) / 1.5f
            else -> 0f
        }.coerceIn(0f, 1f)

        // Day sky vs Golden Hour vs Deep Egyptian Night
        val dayTop = floatArrayOf(0.18f, 0.44f, 0.78f)
        val dayHor = floatArrayOf(0.68f, 0.80f, 0.90f)
        val goldTop = floatArrayOf(0.28f, 0.34f, 0.56f)
        val goldHor = floatArrayOf(0.95f, 0.63f, 0.35f)
        val nightTop = floatArrayOf(0.03f, 0.05f, 0.12f)
        val nightHor = floatArrayOf(0.08f, 0.12f, 0.22f)

        var topR = lerp(dayTop[0], goldTop[0], goldenFactor)
        var topG = lerp(dayTop[1], goldTop[1], goldenFactor)
        var topB = lerp(dayTop[2], goldTop[2], goldenFactor)
        var horR = lerp(dayHor[0], goldHor[0], goldenFactor)
        var horG = lerp(dayHor[1], goldHor[1], goldenFactor)
        var horB = lerp(dayHor[2], goldHor[2], goldenFactor)

        topR = lerp(topR, nightTop[0], nightFactor)
        topG = lerp(topG, nightTop[1], nightFactor)
        topB = lerp(topB, nightTop[2], nightFactor)
        horR = lerp(horR, nightHor[0], nightFactor)
        horG = lerp(horG, nightHor[1], nightFactor)
        horB = lerp(horB, nightHor[2], nightFactor)

        val sunR = lerp(lerp(1.0f, 1.0f, goldenFactor), 0.32f, nightFactor)
        val sunG = lerp(lerp(0.96f, 0.72f, goldenFactor), 0.40f, nightFactor)
        val sunB = lerp(lerp(0.88f, 0.42f, goldenFactor), 0.62f, nightFactor)

        val ambR = lerp(lerp(0.46f, 0.42f, goldenFactor), 0.16f, nightFactor)
        val ambG = lerp(lerp(0.48f, 0.35f, goldenFactor), 0.19f, nightFactor)
        val ambB = lerp(lerp(0.55f, 0.38f, goldenFactor), 0.30f, nightFactor)

        val lightDirY = if (nightFactor > 0.7f) 0.55f else sunY.coerceAtLeast(0.18f)
        val lampIntensity = when {
            h < 5.8f || h >= 18.0f -> 1f
            h in 17.0f..18.0f -> (h - 17.0f)
            else -> 0f
        }

        return AtmosphereLighting(
            skyTopR = topR, skyTopG = topG, skyTopB = topB,
            skyHorizonR = horR, skyHorizonG = horG, skyHorizonB = horB,
            fogR = horR, fogG = horG, fogB = horB,
            sunDirX = sunX, sunDirY = lightDirY, sunDirZ = sunZ,
            sunR = sunR, sunG = sunG, sunB = sunB,
            ambientR = ambR, ambientG = ambG, ambientB = ambB,
            nightFactor = nightFactor,
            lampIntensity = lampIntensity
        )
    }
}

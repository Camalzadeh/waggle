package io.github.camalzadeh.waggle.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import io.github.camalzadeh.waggle.domain.monitor.HealthLevel

/** The Waggle palette: everything a hive is made of. */
object HiveColors {
    /** Fresh honey: the primary accent. */
    val Honey = Color(0xFFF6B23C)

    /** Dark, aged honey for depth and pressed states. */
    val HoneyDeep = Color(0xFFD98A0B)

    /** Beeswax cream: caps, borders and text on dark surfaces. */
    val Wax = Color(0xFFFFF1C9)

    /** Old comb brown: text and outlines on light surfaces. */
    val Comb = Color(0xFF5A3A1E)

    /** Pollen yellow: highlights and the forager's baskets. */
    val Pollen = Color(0xFFFFD84D)

    /** Clover green: a calm, healthy hive. */
    val Clover = Color(0xFF8CCB5E)

    /** Nectar orange: a stressed hive. */
    val Nectar = Color(0xFFF27A2E)

    /** Sting red: critical problems and intruders. */
    val Sting = Color(0xFFE5484D)

    /** Royal purple: the Kotlin accent, worn by the queen and the guard. */
    val Royal = Color(0xFF7F52FF)

    /** Night comb: the darkest surface of the hive at night. */
    val NightComb = Color(0xFF17110B)

    /** Bee stripes. */
    val Stripe = Color(0xFF2B1C0E)
}

/** Colour of a honeycomb cell for a given health level. */
@Composable
fun levelColor(level: HealthLevel): Color = when (level) {
    HealthLevel.Calm -> HiveColors.Clover
    HealthLevel.Busy -> HiveColors.Honey
    HealthLevel.Stressed -> HiveColors.Nectar
    HealthLevel.Critical -> HiveColors.Sting
}

/** Colour for a 0..100 vitality score, using the same scale as the cells. */
fun scoreColor(score: Int): Color = when {
    score >= 80 -> HiveColors.Clover
    score >= 55 -> HiveColors.Honey
    score >= 30 -> HiveColors.Nectar
    else -> HiveColors.Sting
}

package com.layfate.tinybit.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.ZoneId

/** The current time, updated on every whole second. */
@Composable
fun rememberClock(): State<Long> = produceState(System.currentTimeMillis()) {
    while (true) {
        value = System.currentTimeMillis()
        delay(1_000 - value % 1_000)
    }
}

/** "2d 4h", "3:07:12" or "4:05" until [ms] runs out. */
fun countdown(ms: Long): String {
    val s = (ms.coerceAtLeast(0) + 999) / 1_000
    val d = s / 86_400
    val h = s % 86_400 / 3_600
    val m = s % 3_600 / 60
    return when {
        d > 0 -> "${d}d ${h}h"
        h > 0 -> "%d:%02d:%02d".format(h, m, s % 60)
        else -> "%d:%02d".format(m, s % 60)
    }
}

/** Epoch millis of the start of local day [epochDay]. */
fun startOfDay(epochDay: Long): Long =
    LocalDate.ofEpochDay(epochDay).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

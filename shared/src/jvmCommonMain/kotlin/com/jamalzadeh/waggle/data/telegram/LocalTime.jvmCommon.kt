package com.jamalzadeh.waggle.data.telegram

import java.time.LocalDateTime

actual fun localHour(): Int = LocalDateTime.now().hour

actual fun localDate(): String = LocalDateTime.now().toLocalDate().toString()

package com.jamalzadeh.waggle.data.telegram

/** The hour (0-23) on the device's own clock and time zone. */
expect fun localHour(): Int

/** Today's date on the device's clock, as `yyyy-mm-dd`. */
expect fun localDate(): String

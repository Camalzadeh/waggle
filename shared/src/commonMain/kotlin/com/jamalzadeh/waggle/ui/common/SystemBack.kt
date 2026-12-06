package com.jamalzadeh.waggle.ui.common

import androidx.compose.runtime.Composable

/**
 * Runs [onBack] instead of the default action when the system back button is pressed,
 * so an open card or the tour closes before the screen does. Desktop has no system back.
 */
@Composable
expect fun SystemBackHandler(enabled: Boolean = true, onBack: () -> Unit)

package io.github.camalzadeh.waggle.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
data object ApiaryRoute

@Serializable
data class HiveRoute(val id: String)

@Serializable
data object PropolisRoute

@Serializable
data object KitRoute

@Serializable
data object FieldGuideRoute

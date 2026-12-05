package com.jamalzadeh.waggle

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.jamalzadeh.waggle.ui.navigation.ApiaryRoute
import com.jamalzadeh.waggle.ui.navigation.FieldGuideRoute
import com.jamalzadeh.waggle.ui.navigation.HiveRoute
import com.jamalzadeh.waggle.ui.navigation.KitRoute
import com.jamalzadeh.waggle.ui.navigation.PropolisRoute
import com.jamalzadeh.waggle.ui.screen.apiary.ApiaryScreen
import com.jamalzadeh.waggle.ui.screen.guide.FieldGuideScreen
import com.jamalzadeh.waggle.ui.screen.hive.HiveScreen
import com.jamalzadeh.waggle.ui.screen.kit.KitScreen
import com.jamalzadeh.waggle.ui.screen.propolis.PropolisScreen
import com.jamalzadeh.waggle.ui.theme.WaggleTheme

@Composable
fun App(startDestination: Any = ApiaryRoute) {
    WaggleTheme(darkTheme = true) {
        // Surface sets the default text colour for every screen.
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            val nav = rememberNavController()
            NavHost(navController = nav, startDestination = startDestination, modifier = Modifier.fillMaxSize()) {
                composable<ApiaryRoute> {
                    ApiaryScreen(
                        onOpenHive = { nav.navigate(HiveRoute(it)) },
                        onOpenPropolis = { nav.navigate(PropolisRoute) },
                        onOpenKit = { nav.navigate(KitRoute) },
                        onOpenGuide = { nav.navigate(FieldGuideRoute) },
                    )
                }
                composable<HiveRoute> { entry ->
                    HiveScreen(
                        hiveId = entry.toRoute<HiveRoute>().id,
                        onBack = { nav.popBackStack() },
                        onOpenPropolis = { nav.navigate(PropolisRoute) },
                        onOpenGuide = { nav.navigate(FieldGuideRoute) },
                    )
                }
                composable<PropolisRoute> { PropolisScreen(onBack = { nav.popBackStack() }) }
                composable<KitRoute> { KitScreen(onBack = { nav.popBackStack() }) }
                composable<FieldGuideRoute> { FieldGuideScreen(onBack = { nav.popBackStack() }) }
            }
        }
    }
}

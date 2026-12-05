package io.github.camalzadeh.waggle

import android.app.Application
import io.github.camalzadeh.waggle.di.initKoin
import org.koin.android.ext.koin.androidContext

class WaggleApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        initKoin { androidContext(this@WaggleApplication) }
    }
}

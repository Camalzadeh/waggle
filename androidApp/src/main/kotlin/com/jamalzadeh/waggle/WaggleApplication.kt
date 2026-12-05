package com.jamalzadeh.waggle

import android.app.Application
import com.jamalzadeh.waggle.di.initKoin
import org.koin.android.ext.koin.androidContext

class WaggleApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        initKoin { androidContext(this@WaggleApplication) }
    }
}

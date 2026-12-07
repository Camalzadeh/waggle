package com.jamalzadeh.waggle.di

import com.jamalzadeh.waggle.data.apiary.Apiary
import com.jamalzadeh.waggle.data.apiary.BeeSessions
import com.jamalzadeh.waggle.data.llm.LlmFactory
import com.jamalzadeh.waggle.data.settings.WaggleSettings
import com.jamalzadeh.waggle.data.telegram.WaggleDance
import com.jamalzadeh.waggle.ui.screen.apiary.ApiaryViewModel
import com.jamalzadeh.waggle.ui.screen.hive.HiveViewModel
import com.jamalzadeh.waggle.ui.screen.kit.KitViewModel
import com.jamalzadeh.waggle.ui.screen.propolis.PropolisViewModel
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.core.context.startKoin
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.KoinAppDeclaration
import org.koin.dsl.module

/** Creates the platform HTTP client (OkHttp on Android and Desktop). */
expect fun createHttpClient(config: io.ktor.client.HttpClientConfig<*>.() -> Unit): HttpClient

/** Creates the platform SSH client. */
expect fun createSshClient(): com.jamalzadeh.waggle.domain.hive.SshClient

val dataModule = module {
    single { CoroutineScope(SupervisorJob() + Dispatchers.Default) }
    single {
        createHttpClient {
            install(HttpTimeout) {
                requestTimeoutMillis = 90_000
                // Reasoning models can think for a while before the first byte arrives.
                socketTimeoutMillis = 90_000
                connectTimeoutMillis = 15_000
            }
        }
    }
    single { WaggleSettings() }
    single { LlmFactory(get()) }
    single { Apiary(get(), createSshClient(), get(), com.jamalzadeh.waggle.domain.hive.createSecretVault()) }
    single { BeeSessions(get(), get(), get(), get()) }
    single { WaggleDance(get(), get(), get(), get()).also { it.start() } }
}

val uiModule = module {
    viewModel { ApiaryViewModel(get(), get()) }
    viewModel { params -> HiveViewModel(params.get(), get(), get(), get()) }
    viewModel { PropolisViewModel(get(), get()) }
    viewModel { KitViewModel(get(), get()) }
}

fun initKoin(appDeclaration: KoinAppDeclaration = {}) {
    startKoin {
        appDeclaration()
        modules(dataModule, uiModule)
    }
}

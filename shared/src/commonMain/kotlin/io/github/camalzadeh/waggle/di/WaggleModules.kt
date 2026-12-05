package io.github.camalzadeh.waggle.di

import io.github.camalzadeh.waggle.data.apiary.Apiary
import io.github.camalzadeh.waggle.data.apiary.BeeSessions
import io.github.camalzadeh.waggle.data.llm.LlmFactory
import io.github.camalzadeh.waggle.data.settings.WaggleSettings
import io.github.camalzadeh.waggle.data.telegram.WaggleDance
import io.github.camalzadeh.waggle.ui.screen.apiary.ApiaryViewModel
import io.github.camalzadeh.waggle.ui.screen.hive.HiveViewModel
import io.github.camalzadeh.waggle.ui.screen.kit.KitViewModel
import io.github.camalzadeh.waggle.ui.screen.propolis.PropolisViewModel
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
expect fun createSshClient(): io.github.camalzadeh.waggle.domain.hive.SshClient

val dataModule = module {
    single { CoroutineScope(SupervisorJob() + Dispatchers.Default) }
    single {
        createHttpClient {
            install(HttpTimeout) {
                requestTimeoutMillis = 90_000
                connectTimeoutMillis = 15_000
            }
        }
    }
    single { WaggleSettings() }
    single { LlmFactory(get()) }
    single { Apiary(get(), createSshClient(), get()) }
    single { BeeSessions(get(), get(), get(), get()) }
    single { WaggleDance(get(), get(), get(), get()).also { it.start() } }
}

val uiModule = module {
    viewModel { ApiaryViewModel(get(), get()) }
    viewModel { params -> HiveViewModel(params.get(), get(), get()) }
    viewModel { PropolisViewModel(get(), get()) }
    viewModel { KitViewModel(get(), get()) }
}

fun initKoin(appDeclaration: KoinAppDeclaration = {}) {
    startKoin {
        appDeclaration()
        modules(dataModule, uiModule)
    }
}

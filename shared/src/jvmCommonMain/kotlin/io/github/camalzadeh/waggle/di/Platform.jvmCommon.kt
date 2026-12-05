package io.github.camalzadeh.waggle.di

import io.github.camalzadeh.waggle.data.hive.JschSshClient
import io.github.camalzadeh.waggle.domain.hive.SshClient
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.okhttp.OkHttp

actual fun createHttpClient(config: HttpClientConfig<*>.() -> Unit): HttpClient = HttpClient(OkHttp, config)

actual fun createSshClient(): SshClient = JschSshClient()

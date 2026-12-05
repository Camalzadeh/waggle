package com.jamalzadeh.waggle.di

import com.jamalzadeh.waggle.data.hive.JschSshClient
import com.jamalzadeh.waggle.domain.hive.SshClient
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.okhttp.OkHttp

actual fun createHttpClient(config: HttpClientConfig<*>.() -> Unit): HttpClient = HttpClient(OkHttp, config)

actual fun createSshClient(): SshClient = JschSshClient()

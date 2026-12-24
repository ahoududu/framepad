package com.framepad.data.network

import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

object HttpClientFactory {

  val shared: OkHttpClient by lazy {
    OkHttpClient.Builder()
      .connectionPool(ConnectionPool(8, 5, TimeUnit.MINUTES))
      .connectTimeout(4, TimeUnit.SECONDS)
      .readTimeout(6, TimeUnit.SECONDS)
      .writeTimeout(6, TimeUnit.SECONDS)
      .pingInterval(15, TimeUnit.SECONDS)
      .build()
  }

  val imageClient: OkHttpClient by lazy {
    shared.newBuilder()
      .connectTimeout(8, TimeUnit.SECONDS)
      .readTimeout(20, TimeUnit.SECONDS)
      .writeTimeout(10, TimeUnit.SECONDS)
      .build()
  }

  fun createWebSocketClient(trustSelfSigned: Boolean = false): OkHttpClient {
    return createClient(trustSelfSigned).newBuilder()
      .readTimeout(0, TimeUnit.SECONDS)
      .pingInterval(25, TimeUnit.SECONDS)
      .build()
  }

  private val cachedTrustAllClient: OkHttpClient by lazy {
    val trustAll = arrayOf<TrustManager>(
      object : X509TrustManager {
        override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
        override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
        override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
      }
    )
    val sslContext = SSLContext.getInstance("TLS").apply {
      init(null, trustAll, SecureRandom())
    }
    shared.newBuilder()
      .sslSocketFactory(sslContext.socketFactory, trustAll[0] as X509TrustManager)
      .hostnameVerifier { _, _ -> true }
      .build()
  }

  fun createClient(trustSelfSigned: Boolean): OkHttpClient {
    return if (!trustSelfSigned) shared else cachedTrustAllClient
  }
}

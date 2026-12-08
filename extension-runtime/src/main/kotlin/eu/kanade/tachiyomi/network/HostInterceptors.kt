package eu.kanade.tachiyomi.network

import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException

/** Keep unexpected extension interceptor failures on OkHttp's error channel. */
class UncaughtExceptionInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response = try {
        chain.proceed(chain.request())
    } catch (e: IOException) {
        throw e
    } catch (e: LinkageError) {
        throw IOException("Extension runtime dependency unavailable", e)
    } catch (e: Exception) {
        throw IOException("Extension interceptor failed", e)
    }
}

/** Supply a UA only when the source has not provided its own. */
class UserAgentInterceptor(private val provider: () -> String) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val actual = if (request.header("User-Agent").isNullOrBlank()) {
            request.newBuilder().header("User-Agent", provider()).build()
        } else request
        return chain.proceed(actual)
    }
}

/**
 * Share the WebView cookie jar via NetworkHelper; never solve or bypass a challenge.
 * Report a challenge response as an HTTP failure rather than parse it as a catalogue.
 * The name is part of the KeiSource host contract (checked by extensions at runtime).
 */
class CloudflareInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val response = chain.proceed(chain.request())
        if (response.header("cf-mitigated").equals("challenge", ignoreCase = true)) {
            val code = if (response.isSuccessful) 403 else response.code
            response.close()
            throw HttpException(code, captcha = true)
        }
        return response
    }
}

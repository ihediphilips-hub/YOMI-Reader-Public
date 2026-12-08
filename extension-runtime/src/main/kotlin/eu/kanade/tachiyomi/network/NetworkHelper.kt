package eu.kanade.tachiyomi.network
import android.content.Context
import android.webkit.CookieManager
import android.webkit.WebSettings
import okhttp3.*
import java.util.concurrent.TimeUnit
class NetworkHelper(context:Context) {
 private val userAgent = try { WebSettings.getDefaultUserAgent(context)?.takeIf { it.isNotBlank() } ?: FALLBACK_USER_AGENT } catch (e:Exception) { FALLBACK_USER_AGENT }
 val cookieJar:CookieJar=object:CookieJar {
  override fun loadForRequest(url:HttpUrl):List<Cookie> = try { (CookieManager.getInstance().getCookie(url.toString())?:"").split(";").mapNotNull { Cookie.parse(url,it.trim()) } } catch(e:Exception){emptyList()}
  override fun saveFromResponse(url:HttpUrl,cookies:List<Cookie>){try{val m=CookieManager.getInstance();for(cookie in cookies){m.setCookie(url.toString(),cookie.toString())};m.flush()}catch(e:Exception){}}
 }
 val client:OkHttpClient=OkHttpClient.Builder().cookieJar(cookieJar)
  .addInterceptor(UncaughtExceptionInterceptor())
  .addInterceptor(UserAgentInterceptor(::defaultUserAgentProvider))
  .addInterceptor(CloudflareInterceptor())
  .connectTimeout(20,TimeUnit.SECONDS).readTimeout(45,TimeUnit.SECONDS).writeTimeout(45,TimeUnit.SECONDS)
  .callTimeout(240,TimeUnit.SECONDS).retryOnConnectionFailure(true)
  .connectionPool(ConnectionPool(8,5,TimeUnit.MINUTES)).build()
 val cloudflareClient:OkHttpClient get()=client
 fun defaultUserAgentProvider():String=userAgent
 companion object { private const val FALLBACK_USER_AGENT="Mozilla/5.0 (Linux; Android) AppleWebKit/537.36 Yomi/0.7.24" }
}

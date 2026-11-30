package com.kage.reader.core

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.webkit.WebView
import android.webkit.WebViewClient
import com.kage.reader.yomi.bridge.YomiPlatform
import com.kage.reader.yomi.parsers.bitmap.Bitmap
import com.kage.reader.yomi.parsers.bitmap.Rect
import com.kage.reader.yomi.parsers.config.*
import com.kage.reader.yomi.parsers.model.MangaSource
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.Response
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import kotlin.coroutines.resume
import java.io.ByteArrayOutputStream
import android.graphics.Bitmap as AndroidBitmap

/** Android host for the upstream parser contract. No injected JavaScript interfaces. */
class YomiPlatformAndroid(private val context:Context) : YomiPlatform {
    private val jsMutex=Mutex()
    @SuppressLint("SetJavaScriptEnabled")
    override suspend fun evaluateJs(baseUrl:String,script:String):String?=jsMutex.withLock {
        withTimeout(6000) { withContext(Dispatchers.Main) {
            val view=WebView(context)
            view.settings.javaScriptEnabled=true
            view.settings.allowFileAccess=false
            view.settings.allowContentAccess=false
            view.settings.domStorageEnabled=false
            // Parser evaluation is isolated: it cannot read cookies or fetch remote resources.
            view.settings.blockNetworkLoads=true
            try {
                suspendCancellableCoroutine<Unit>{cont ->
                    view.webViewClient=object:WebViewClient(){override fun onPageFinished(v:WebView,url:String){if(cont.isActive)cont.resume(Unit)}}
                    view.loadDataWithBaseURL(null," ","text/html","UTF-8",null)
                    cont.invokeOnCancellation { view.post { view.stopLoading() } }
                }
                suspendCancellableCoroutine<String?>{cont ->
                    view.evaluateJavascript(script){result ->if(cont.isActive)cont.resume(result?.takeUnless { it=="null" })}
                }
            } finally {view.stopLoading();view.destroy()}
        } }
    }
    override fun config(source:MangaSource):MangaSourceConfig {
        val prefs=context.getSharedPreferences("yomi-source-"+source.name,Context.MODE_PRIVATE)
        return object:MangaSourceConfig {
            @Suppress("UNCHECKED_CAST") override fun <T> get(key:ConfigKey<T>):T = when(key){
                is ConfigKey.Domain -> prefs.getString(key.key,key.defaultValue) as T
                is ConfigKey.UserAgent -> prefs.getString(key.key,key.defaultValue) as T
                is ConfigKey.ShowSuspiciousContent -> prefs.getBoolean(key.key,key.defaultValue) as T
                is ConfigKey.SplitByTranslations -> prefs.getBoolean(key.key,key.defaultValue) as T
                is ConfigKey.PreferredImageServer -> prefs.getString(key.key,key.defaultValue) as T
            }
        }
    }
    override fun bitmap(width:Int,height:Int):Bitmap=YomiBitmap(AndroidBitmap.createBitmap(width,height,AndroidBitmap.Config.ARGB_8888))
    override fun redraw(response:Response,redraw:(Bitmap)->Bitmap):Response {
        val bytes=response.body?.bytes() ?: throw java.io.IOException("Missing image response")
        val native=android.graphics.BitmapFactory.decodeByteArray(bytes,0,bytes.size) ?: throw java.io.IOException("Image decode failed")
        val src=YomiBitmap(native);var result:YomiBitmap?=null
        try {
            result=redraw(src) as YomiBitmap
            val out=ByteArrayOutputStream();result.native.compress(AndroidBitmap.CompressFormat.PNG,100,out)
            return response.newBuilder().body(out.toByteArray().toResponseBody("image/png".toMediaType())).build()
        } finally {if(result!=null && result!==src)result.native.recycle();src.native.recycle()}
    }
}
class YomiBitmap(val native:AndroidBitmap):Bitmap {
    override val width get()=native.width
    override val height get()=native.height
    override fun drawBitmap(sourceBitmap:Bitmap,src:Rect,dst:Rect) {
        Canvas(native).drawBitmap((sourceBitmap as YomiBitmap).native,android.graphics.Rect(src.left,src.top,src.right,src.bottom),android.graphics.Rect(dst.left,dst.top,dst.right,dst.bottom),null)
    }
}

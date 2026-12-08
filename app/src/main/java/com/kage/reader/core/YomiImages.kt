package com.kage.reader.core

import com.kage.reader.sources.CancellationToken
import com.kage.reader.yomi.bridge.YomiEngine
import com.kage.reader.yomi.parsers.model.MangaParserSource
import kotlinx.coroutines.*
import okhttp3.Request
import java.util.concurrent.TimeUnit

/** Full parser favicon discovery + pooled, short-budget icon transport. */
class YomiImages(private val engine:YomiEngine):ImageLoader.SourceImages {
    private val fast=engine.context.httpClient.newBuilder().connectTimeout(3,TimeUnit.SECONDS).readTimeout(4,TimeUnit.SECONDS).callTimeout(6,TimeUnit.SECONDS).build()
    private val faviconParsers=java.util.concurrent.ConcurrentHashMap<String,com.kage.reader.yomi.parsers.MangaParser>()
    private val fastContext=object:com.kage.reader.yomi.parsers.MangaLoaderContext(){
        override val httpClient=fast
        override val cookieJar=engine.context.cookieJar
        override fun getConfig(source:com.kage.reader.yomi.parsers.model.MangaSource)=engine.context.getConfig(source)
        override fun getDefaultUserAgent()=engine.context.getDefaultUserAgent()
        override suspend fun evaluateJs(script:String)=engine.context.evaluateJs(script)
        override suspend fun evaluateJs(baseUrl:String,script:String)=engine.context.evaluateJs(baseUrl,script)
        override fun redrawImageResponse(response:okhttp3.Response,redraw:(com.kage.reader.yomi.parsers.bitmap.Bitmap)->com.kage.reader.yomi.parsers.bitmap.Bitmap)=engine.context.redrawImageResponse(response,redraw)
        override fun createBitmap(width:Int,height:Int)=engine.context.createBitmap(width,height)
    }
    override fun supports(sourceId:String)=PluginManager.get().extensionBridge(sourceId)!=null || engine.source(sourceId)!=null
    override fun image(sourceId:String,url:String,token:CancellationToken):ByteArray {
        val extension=PluginManager.get().extensionBridge(sourceId)
        if(extension!=null && (extension.canHandleImage(url)||engine.source(sourceId)==null))return extension.image(url,token)
        return engine.imageBytes(sourceId,url,token)
    }
    override fun logos(sourceId:String,size:Int,token:CancellationToken):List<String>{
        val source=engine.source(sourceId) ?: return emptyList()
        return source.block(token){
            val p=faviconParsers.computeIfAbsent(sourceId){fastContext.newParserInstance(MangaParserSource.valueOf(source.parserName))}
            var icons=p.getFavicons();val result=ArrayList<String>()
            while(icons.isNotEmpty()){val icon=icons.find(size)?:break;result.add(icon.url);icons-=icon};result
        }
    }
    override fun logo(sourceId:String,url:String,token:CancellationToken):ByteArray {
        token.throwIfCancelled()
        val call=fast.newCall(Request.Builder().url(url).build());val hook=Runnable{call.cancel()};token.onCancel(hook)
        try {return call.execute().use { r ->
            if(!r.isSuccessful)throw java.io.IOException("Icon unavailable")
            val body=r.body ?: throw java.io.IOException("Empty icon")
            body.byteStream().use { input ->
                val out=java.io.ByteArrayOutputStream();val buf=ByteArray(8192);var n=0
                while(true){token.throwIfCancelled();val read=input.read(buf);if(read<0)break;n+=read;if(n>2*1024*1024)throw java.io.IOException("Icon too large");out.write(buf,0,read)};out.toByteArray()
            }
        }}finally{token.removeHook(hook)}
    }
}

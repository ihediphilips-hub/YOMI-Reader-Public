package com.kage.reader.yomi.bridge

import com.google.gson.Gson
import com.kage.reader.sources.*
import com.kage.reader.yomi.parsers.bitmap.Bitmap
import com.kage.reader.yomi.parsers.config.*
import com.kage.reader.yomi.parsers.model.MangaParserSource
import com.kage.reader.yomi.parsers.network.OkHttpWebClient
import okhttp3.*
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.ResponseBody.Companion.toResponseBody
import java.io.File

object YomiEngineSelfTest {
    private var checks=0
    private fun check(ok:Boolean,why:String){checks++;if(!ok)throw AssertionError(why)}
    val platform=object:YomiPlatform {
        override suspend fun evaluateJs(baseUrl:String,script:String):String?=throw UnsupportedOperationException("Android JS not tested")
        override fun bitmap(width:Int,height:Int):Bitmap=throw UnsupportedOperationException("Android bitmap not tested")
        override fun redraw(response:Response,redraw:(Bitmap)->Bitmap):Response=throw UnsupportedOperationException("Android image not tested")
        override fun config(source:com.kage.reader.yomi.parsers.model.MangaSource)=object:MangaSourceConfig{override fun<T>get(key:ConfigKey<T>):T=key.defaultValue}
    }
    private fun browserCookieJarTest(root:File) {
        root.mkdirs()
        val context=YomiContext(File(root,"browser-cookie-jar"),platform)
        val received=java.util.concurrent.atomic.AtomicInteger()
        context.session=object:WebsiteSession {
            override fun userAgent()="Yomi browser cookie agent"
            override fun cookies(url:String):String?="cf_clearance=browser-clearance; sid=browser-path"
            override fun receiveCookies(url:String,headers:Map<String,List<String>>) {
                if(headers["Set-Cookie"]?.any { it.startsWith("sid=local-path") }==true)received.incrementAndGet()
            }
            override fun cachePartition(url:String)="browser-cookie-test"
            override fun verify(url:String,headers:Map<String,String>,token:CancellationToken)=true
        }
        val imageUrl="https://cdn.cookie-fixture.invalid/chapter/page-1.jpg".toHttpUrl()
        val local=Cookie.parse(imageUrl,"sid=local-path; Path=/")!!
        context.cookieJar.saveFromResponse(imageUrl,listOf(local))
        val loaded=context.cookieJar.loadForRequest(imageUrl)
        check(loaded.any { it.name=="cf_clearance" && it.value=="browser-clearance" },
            "WebView clearance cookie is visible to parser OkHttp on a CDN subdomain")
        check(loaded.count { it.name=="sid" }==2,
            "cookie jar preserves same-name cookies with distinct paths")
        check(received.get()==1,"OkHttp Set-Cookie is synchronised back into the shared browser session")
    }
    private fun verificationTokenTest(root:File) {
        root.mkdirs()
        val context=YomiContext(File(root,"verification-token"),platform)
        val verifies=java.util.concurrent.atomic.AtomicInteger()
        context.session=object:WebsiteSession {
            override fun userAgent()="Yomi test agent"
            override fun cookies(url:String):String?=null
            override fun receiveCookies(url:String,headers:Map<String,List<String>>) {}
            override fun cachePartition(url:String)="verification-test"
            override fun verify(url:String,headers:Map<String,String>,token:CancellationToken):Boolean {
                verifies.incrementAndGet()
                return true
            }
        }
        context.httpClient=context.httpClient.newBuilder().addInterceptor { chain ->
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(403).message("Forbidden")
                .header("Content-Type","text/html")
                .body("<html><title>Just a moment...</title></html>".toResponseBody("text/html".toMediaType()))
                .build()
        }.build()
        val parser=context.newParserInstance(MangaParserSource.MANGADEX)
        val web=OkHttpWebClient(context.httpClient,parser.source,context::getRequestTag)
        try { runBlocking { web.httpGet("https://fixture.invalid/challenge") } } catch (_:Exception) {}
        check(verifies.get()==0,"background parser request cannot launch verification")
        val userToken=CancellationToken().allowInteractiveVerification()
        try { runBlocking(context.requestTagContext(userToken)) { web.httpGet("https://fixture.invalid/challenge") } } catch (_:Exception) {}
        check(verifies.get()==1,"user-initiated parser request carries verification permission")
    }
    @JvmStatic fun main(args:Array<String>){
        val project=File(args[0]);val root=File(args[1]);root.deleteRecursively();root.mkdirs()
        browserCookieJarTest(File(root,"browser-cookie-test"))
        verificationTokenTest(File(root,"verification-test"))
        val registry=SourceRegistry()
        val original=com.google.gson.JsonParser.parseString(File(project,"app/src/main/assets/sources.json").readText()).asJsonObject.getAsJsonArray("sources")
        for(x in original){
            val v=x.asJsonObject
            registry.addInfo(SourceInfo.Builder(v["id"].asString,v["name"].asString)
                .baseUrl(v["baseUrl"].asString)
                .note(v.get("note")?.asString ?: "")
                .verified(v.get("verified")?.asBoolean ?: false)
                .researchStatus(v.get("researchStatus")?.asString ?: "NOT_YET_RESEARCHED")
                .researchNote(v.get("researchNote")?.asString ?: "")
                .build())
        }
        val engine=YomiEngine(root,platform);val start=System.nanoTime();val stats=engine.register(registry)
        println("REGISTRATION "+stats+" elapsedMs="+(System.nanoTime()-start)/1000000)
        println("MERGED_SOURCE_COUNT="+registry.getInfos().size)
        check(stats["upstreamCatalogue"]!!>1200,"full catalogue imported")
        check(stats["registered"]==stats["upstreamCatalogue"],"every upstream parser registered, no silent exclusion")
        check(registry.problems.isEmpty(),"named registration problems: ${registry.problems}")
        // Every generated adapter must retain explicit provenance about what registration
        // proves. An upstream @Broken flag is maintenance metadata, not a live-site probe.
        val parserMap=com.google.gson.JsonParser.parseString(File(root,"source-map.json").readText()).asJsonArray
        for(entry in parserMap) {
            val row=entry.asJsonObject
            val info=registry.effectiveInfo(row["sourceId"].asString)
                ?: throw AssertionError("missing registered source metadata for ${row["sourceId"].asString}")
            val evidence=info.researchNote
            check(!registry.isAvailable(row["sourceId"].asString),
                "${row["parserId"].asString} parser-only registration is not user-visible before verification")
            if(row["broken"].asString=="true") {
                check(evidence.contains("Upstream parser is marked broken"),
                    "${row["parserId"].asString} preserves its upstream broken marker")
            } else {
                check(evidence.contains("Upstream parser is registered"),
                    "${row["parserId"].asString} records registration without claiming live availability")
            }
        }
        // A parser-catalogue import must not replace a known, verified legacy connector.
        val legacyInfo=SourceInfo.Builder("mangaeclipse","Verified legacy MangaEclipse")
            .baseUrl("https://mangaeclipse.com").verified(true).researchStatus("WORKING")
            .capability(Capability.POPULAR).capability(Capability.DETAILS)
            .capability(Capability.CHAPTERS).capability(Capability.PAGES).build()
        val legacy=object:MangaSource { override fun getInfo()=legacyInfo }
        val protectedRegistry=SourceRegistry()
        protectedRegistry.registerConnector(legacy)
        val protectedEngine=YomiEngine(File(root,"verified-legacy"),platform)
        protectedEngine.register(protectedRegistry)
        check(protectedRegistry.getConnector("mangaeclipse")===legacy,
            "unverified upstream parser never replaces an already verified legacy connector")
        check(protectedRegistry.isAvailable("mangaeclipse"),
            "verified legacy connector remains available when upstream parser parity is pending")
        check(protectedRegistry.getConnector("yomi_mangaeclipse") is YomiSource,
            "unverified upstream parser remains separately registered for repair work")
        check(!protectedRegistry.isAvailable("yomi_mangaeclipse"),
            "unverified upstream parser is not exposed as an app source")

        val aSources=registry.getInfos().filter { it.name.startsWith("A",ignoreCase=true) }.sortedBy { it.name.lowercase() }
        println("A_SOURCE_AUDIT_BEGIN count=${aSources.size}")
        for(info in aSources) println("A_SOURCE_AUDIT|${info.id}|${info.name}|${info.baseUrl}|${info.engine}|${info.researchStatus}|${registry.statusOf(info.id)}|${info.unsupported}")
        println("A_SOURCE_AUDIT_END")
        // These A-batch sites have dedicated upstream extension parsers. Verify that
        // the mixed registry maps them back onto their existing source IDs.
        // Assert only parser/source mappings confirmed by the generated upstream catalogue.
        // Similar names and migrated domains are not assumed to be equivalent.
        val expectedA=mapOf(
            "arcrelight" to ("ARCRELIGHT" to "arc-relight.com"),
            "assortedscans" to ("ASSORTEDSCANS" to "assortedscans.com"),
            "aquamanga" to ("AQUAMANGA" to "aquareader.net"),
            "aryascans" to ("ARYASCANS" to "aryascans.com"),
            "araznovel" to ("ARAZNOVEL" to "araznovel.com"),
            "arabtoons" to ("ARABTOONS" to "arabtoons.net"),
            "apollcomics" to ("APOLL_COMICS" to "apollcomics.es"),
            "arthurscan" to ("ARTHUR_SCAN" to "arthurscan.xyz"),
            "arvencomics" to ("ARVENSCANS" to "arvencomics.com"),
            "yomi_asurascans" to ("ASURASCANS" to "asuracomic.net"),
            "yomi_azoramoon" to ("AZORAMOON" to "azoramoon.com")
        )
        for((sourceId,expected) in expectedA) {
            val (parserId,domain)=expected
            check(MangaParserSource.entries.any { it.name==parserId }, "$parserId exists in upstream parser catalogue")
            val source=registry.getConnector(sourceId) as? YomiSource
            check(source!=null, "$sourceId maps to an implemented upstream parser")
            if(source!=null) {
                check(source.parserName==parserId, "$sourceId uses $parserId")
                check(source.getInfo().baseUrl.contains(domain), "$sourceId uses current domain $domain")
            }
        }
        val arazImage="https://cdn.araznovel.com/reader/chapter-1/page-1.jpg"
        val arazProxy="https://manga.araznovel.com/proxy?u="+java.util.Base64.getEncoder().encodeToString(arazImage.toByteArray())
        val arazData=java.util.Base64.getEncoder().encodeToString(arazProxy.toByteArray())
        val arazHtml="""<div class="ao-reader-images"><img class="ao-reader-images__img" data-src="$arazData"></div>"""
        check(parseArazNovelImageUrls(arazHtml,"https://manga.araznovel.com/series/demo/chapter/1")==listOf(arazImage),
            "ArazNovel page URLs are decoded after manual Turnstile verification")
        for(s in MangaParserSource.entries){
            val p=engine.parser(s.name);check(p.source==s,s.name+" identity");check(p.domain.isNotBlank(),s.name+" domain");check(p.availableSortOrders.isNotEmpty(),s.name+" sorts")
        }
        check(registry.getConnector("mangaeclipse") is YomiSource,"legacy source id preserved")
        check(registry.effectiveInfo("mangaeclipse").engine=="yomi-parser","effective metadata replaced")
        check(!registry.effectiveInfo("mangaeclipse").verified,"not falsely device-verified")
        check(registry.effectiveInfo("mangaeclipse").researchStatus=="FIXTURE_BACKED_DEVICE_UNVERIFIED",
            "original source research status survives upstream parser registration")
        check(registry.effectiveInfo("mangaeclipse").researchNote.contains("Kotatsu parser-catalogue parity wave 6"),
            "original source research note survives upstream parser registration")
        check(registry.effectiveInfo("mangaeclipse").note.contains("Smartphone workflow"),
            "original source note survives upstream parser registration")
        val wave=File(project,"source-engine/src/test/resources/mass/wave6")
        val index=com.google.gson.JsonParser.parseString(File(wave,"index.json").readText()).asJsonArray
        var current:com.google.gson.JsonObject?=null;var requests=0
        val trace=ArrayList<Map<String,String>>()
        engine.context.httpClient=engine.context.httpClient.newBuilder().addInterceptor{chain ->
            requests++;val e=current ?: throw java.io.IOException("No fixture source")
            val id=e["id"].asString;val req=chain.request()
            val base=e["baseUrl"].asString.toHttpUrl()
            val path=java.net.URI(req.url.toString()).path.trimEnd('/')
            val chapter=java.net.URI(e["chapter"].asString).path.trimEnd('/')
            val detail=java.net.URI(e["detail"].asString).path.trimEnd('/')
            val catalogue=java.net.URI(e["popular"].asString.replace("{page}","1")).path.trimEnd('/')
            val body=okio.Buffer().also { req.body?.writeTo(it) }.readUtf8()
            val params=req.url.queryParameterNames.associateWith { req.url.queryParameterValues(it) }
            val listQuery=params==mapOf("order" to listOf("popular"),"page" to listOf("1"))
            val rootQuery=params==mapOf("s" to listOf(""),"post_type" to listOf("wp-manga"),"m_orderby" to listOf("views"))
            val readerQuery=params.isEmpty() || (e["type"].asString=="madara" && params==mapOf("style" to listOf("list")))
            val form=body.split('&').map { it.substringBefore('=') to java.net.URLDecoder.decode(it.substringAfter('=',""),"UTF-8") }.toMap()
            val hostOK=req.url.host.removePrefix("www.")==base.host.removePrefix("www.") && req.url.isHttps
            // Explicit replay aliases are parser tag-index routes, NOT live-route verification.
            val tagIndex=if(id=="doujin69") "/doujin" else catalogue
            val fixture=if(!hostOK) null else when {
                req.method=="GET" && path==chapter && readerQuery -> "reader"
                req.method=="GET" && path==detail && params.isEmpty() -> "details"
                req.method=="GET" && path in setOf(catalogue,tagIndex) && (params.isEmpty() || listQuery) -> "catalogue"
                req.method=="GET" && path=="" && ((id in setOf("manhwabreakup","doujinza") && rootQuery) || params.isEmpty()) -> "catalogue"
                req.method=="POST" && e["type"].asString=="madara" && path==detail+"/ajax/chapters" && params.isEmpty() && body.isEmpty() -> "chapters"
                req.method=="POST" && path=="/wp-admin/admin-ajax.php" && id in setOf("mangaeclipse","tortugaceviri") && params.isEmpty() && form["action"]=="madara_load_more" && form["page"]=="0" -> "catalogue"
                req.method=="POST" && path=="/wp-admin/admin-ajax.php" && e["type"].asString=="madara" && params.isEmpty() && form["action"]=="manga_get_chapters" && !form["manga"].isNullOrBlank() -> "chapters"
                else -> null
            }
            trace.add(mapOf("source" to id,"method" to req.method,"url" to req.url.toString(),"body" to body,"fixture" to (fixture ?: "REJECTED")))
            if(fixture==null) throw java.io.IOException("Unhandled fixture route $id ${req.method} ${req.url}")
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                .body(File(wave,"$id-$fixture.html").readText().toResponseBody("text/html; charset=utf-8".toMediaType())).build()
        }.build()
        // Parsers were constructed with the old client: rebuild in a test-only fresh engine.
        val fresh=YomiEngine(File(root,"fresh"),platform)
        fresh.context.httpClient=engine.context.httpClient
        val reg=SourceRegistry()
        for(x in original){val v=x.asJsonObject;reg.addInfo(SourceInfo.Builder(v["id"].asString,v["name"].asString).baseUrl(v["baseUrl"].asString).build())}
        fresh.register(reg)
        var passed=0
        val outcomes=ArrayList<Map<String,Any>>()
        for(x in index){
            val e=x.asJsonObject;current=e;val id=e["id"].asString
            val source=reg.getConnector(id)!!;val t=CancellationToken()
            try{
                // A route regression must fail, even if the returned HTML would parse.
                val base=e["baseUrl"].asString
                val invalid=listOf(
                    Request.Builder().url("https://foreign.invalid/manga/").build(),
                    Request.Builder().url(base+"/not-a-captured-route/").build(),
                    Request.Builder().url(e["detail"].asString).delete().build(),
                    Request.Builder().url(e["popular"].asString.replace("{page}","99")+(if(e["popular"].asString.contains("?")) "&" else "?")+"unexpected=1").build(),
                    Request.Builder().url(e["detail"].asString.replace("https://","http://")).build())
                for(bad in invalid) {
                    try { engine.context.httpClient.newCall(bad).execute().use { }; throw AssertionError(id+" invalid route accepted: "+bad.url) }
                    catch(expected:java.io.IOException) { check(expected.message?.contains("Unhandled fixture route")==true,id+" explicit route rejection") }
                }
                val list=source.getPopular(1,t);check(list.items.isNotEmpty(),id+" catalogue")
                // Select original capture's manga rather than assuming sort order.
                val mid=e["detail"].asString.removePrefix(e["baseUrl"].asString)
                val entry=list.items.firstOrNull{java.net.URI(it.id).path.trimEnd('/')==java.net.URI(mid).path.trimEnd('/')}
                check(entry!=null,id+" captured manga must be in real catalogue: "+mid)
                val captured=entry!!
                val d=source.getDetails(captured.id,t);check(d.title.isNotEmpty(),id+" details")
                val cs=source.getChapters(captured.id,t);check(cs.isNotEmpty(),id+" chapters")
                val cid=e["chapter"].asString.removePrefix(e["baseUrl"].asString)
                val selected=cs.firstOrNull{java.net.URI(it.id).path.trimEnd('/')==java.net.URI(cid).path.trimEnd('/')}
                check(selected!=null,id+" captured chapter must be in real chapters: "+cid)
                val pages=source.getPages(captured.id,selected!!.id,t);check(pages.isNotEmpty(),id+" pages")
                check(cs.size==e["chapters"].asInt,id+" recorded chapter count")
                check(pages.size==e["pages"].asInt,id+" recorded page count")
                check(list.items.map { it.id }.toSet().size==list.items.size,id+" unique catalogue identifiers")
                if(id=="mangasusuku") {
                    check(list.items.size==20,"MangaSusuku actual fixture has 20 unique cards")
                    check(e["cards"].asInt==40,"MangaSusuku retained historical index cards=40")
                }
                check(source.imageHeaders["X-Yomi-Source"]==id,id+" source-aware image interceptor")
                passed++;outcomes.add(mapOf("source" to id,"result" to "PASS","cards" to list.items.size,"recordedCards" to e["cards"].asInt,"chapters" to cs.size,"pages" to pages.size))
                println("FIXTURE PASS $id chapters=${cs.size} pages=${pages.size}")
            }catch(e:Throwable){if(e !is Exception && e !is AssertionError)throw e;outcomes.add(mapOf("source" to id,"result" to "FAIL","kind" to e.javaClass.simpleName,"message" to (e.message ?: "")));println("FIXTURE FAIL $id ${e.javaClass.simpleName}: ${e.message}");e.printStackTrace()}
        }
        File(root,"fixture-requests.json").writeText(Gson().toJson(trace))
        File(root,"fixture-results.json").writeText(Gson().toJson(outcomes))
        val eligible=index.size()
        check(passed==eligible,"all captured source workflows must pass, regardless of content category")
        val backup=YomiEngine(File(root,"fresh"),platform);backup.context.httpClient=engine.context.httpClient
        val reg2=SourceRegistry();for(x in original){val v=x.asJsonObject;reg2.addInfo(SourceInfo.Builder(v["id"].asString,v["name"].asString).baseUrl(v["baseUrl"].asString).build())};backup.register(reg2)
        val before=requests;val source=reg2.getConnector("mangaeclipse")!! as YomiSource
        val sample=File(root,"fresh/models").listFiles()!!.firstOrNull{it.readText().contains("I Desire To Be Carefree")}
        check(sample!=null,"persisted manga model")
        val sampleId=com.google.gson.JsonParser.parseString(sample!!.readText()).asJsonObject["url"].asString
        check(source.getChapters(sampleId,CancellationToken()).isNotEmpty(),"models survive app restart")
        check(requests==before,"restored chapter list requires no network")
        val cancel=CancellationToken();cancel.cancel();try{source.getPopular(1,cancel);throw AssertionError("cancel not honoured")}catch(e:SourceException){check(e.kind==SourceException.Kind.CANCELLED,"cancellation")}
        for(code in listOf(401,403,404,429,500,503)) {
            try {source.block<Unit>(CancellationToken()){throw org.jsoup.HttpStatusException("fixture",code,"https://fixture.invalid/")};throw AssertionError("HTTP not mapped")}
            catch(e:SourceException){check(e.httpCode==code,"HTTP status preserved $code");check(e.kind==(if(code==404)SourceException.Kind.NOT_FOUND else if(code in listOf(401,403,429))SourceException.Kind.ACCESS_RESTRICTED else SourceException.Kind.SITE_UNAVAILABLE),"HTTP kind $code")}
        }
        try{source.block<Unit>(CancellationToken()){throw YomiBrowserRequired("https://fixture.invalid/")};throw AssertionError("challenge not mapped")}
        catch(e:SourceException){check(e.captcha && e.kind==SourceException.Kind.ACCESS_RESTRICTED,"browser-required mapping")}
        val activeToken=CancellationToken();val started=java.util.concurrent.CountDownLatch(1)
        var activeError:Throwable?=null
        val worker=Thread {try{source.block<Unit>(activeToken){started.countDown();kotlinx.coroutines.delay(30_000)}}catch(e:Throwable){activeError=e}}
        worker.start();check(started.await(2,java.util.concurrent.TimeUnit.SECONDS),"active request started")
        activeToken.cancel();worker.join(2000)
        check(!worker.isAlive && activeError is SourceException && (activeError as SourceException).kind==SourceException.Kind.CANCELLED,"in-flight coroutine cancellation")
        val imageEngine=YomiEngine(File(root,"images"),platform)
        var imageRequest:Request?=null
        val imagePayload=byteArrayOf(1,2,3,4)
        val sharedImageAgent="Yomi shared browser verification agent"
        imageEngine.context.session=object:WebsiteSession {
            override fun userAgent()=sharedImageAgent
            override fun cookies(url:String):String?=null
            override fun receiveCookies(url:String,headers:Map<String,List<String>>) {}
            override fun cachePartition(url:String)="reader-image-agent-test"
            override fun verify(url:String,headers:Map<String,String>,token:CancellationToken)=false
        }
        imageEngine.context.httpClient=imageEngine.context.httpClient.newBuilder().addInterceptor {chain ->
            imageRequest=chain.request()
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                .body(imagePayload.toResponseBody("image/png".toMediaType())).build()
        }.build()
        val imageRegistry=SourceRegistry();imageEngine.register(imageRegistry)
        val imageSource=imageEngine.source("yomi_mangaeclipse")!!
        val imageBytes=imageEngine.imageBytes(imageSource.info.id,"https://mangaeclipse.com/fixture.png",CancellationToken())
        check(imageBytes.contentEquals(imagePayload),"source image gateway payload preserved")
        val expectedHeaders=imageSource.parser.getRequestHeaders()
        for(name in expectedHeaders.names().filterNot { it.equals("Accept",ignoreCase=true) || it.equals("User-Agent",ignoreCase=true) }){
            check(imageRequest!!.header(name)==expectedHeaders[name],"source image header preserved $name")
        }
        val expectedReferer=expectedHeaders["Referer"]?.takeIf { it.isNotBlank() } ?: "https://${imageSource.parser.domain}/"
        check(imageRequest!!.header("Referer")==expectedReferer,"reader image uses parser Referer or source-origin fallback")
        check(imageRequest!!.header("Accept")=="image/webp,image/png;q=0.9,image/jpeg,*/*;q=0.8","reader image request advertises image content types")
        check(imageRequest!!.header("User-Agent")==sharedImageAgent,"reader image request uses the same User-Agent as the verified WebView")
        check(imageRequest!!.header("Cache-Control")?.contains("no-store")==true,"reader image request bypasses stale HTTP cache entries")
        check(imageSource.imageHeaders["Referer"]==expectedReferer,"public image headers include the source-origin Referer")
        check(imageRequest!!.header("X-Yomi-Source")==null,"internal routing header never sent to website")
        // Exercise the Doujinza source as well; content category must not disable its connector.
        current=index.first { it.asJsonObject["id"].asString=="doujinza" }.asJsonObject
        val icons=fresh.source("doujinza")!!.faviconCandidates(64,CancellationToken())
        check(icons.isNotEmpty() && icons.all { it.startsWith("https://") || it.startsWith("http://") },"upstream favicon discovery on captured HTML")
        File(root,"selftest.json").writeText(Gson().toJson(mapOf("checks" to checks,"catalogue" to stats,"fixtures" to outcomes,"deviceTest" to false)))
        println("YomiEngine: $checks checks; $passed/${index.size()} captured workflows; Android not tested")
    }
}

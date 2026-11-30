package com.kage.reader.yomi.bridge

import com.google.gson.Gson
import com.kage.reader.sources.*
import com.kage.reader.yomi.parsers.*
import com.kage.reader.yomi.parsers.bitmap.Bitmap
import com.kage.reader.yomi.parsers.config.*
import com.kage.reader.yomi.parsers.model.*
import kotlinx.coroutines.*
import okhttp3.*
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import java.io.File
import java.net.URI
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import com.kage.reader.sources.MangaSource as AppSource
import com.kage.reader.yomi.parsers.model.MangaSource as ParserSource

/** Platform hooks: Android supplies WebView JavaScript and Bitmap operations. */
interface YomiPlatform {
    suspend fun evaluateJs(baseUrl: String, script: String): String?
    fun redraw(response: Response, redraw: (Bitmap) -> Bitmap): Response
    fun bitmap(width: Int, height: Int): Bitmap
    fun config(source: ParserSource): MangaSourceConfig
}

class YomiContext(private val root: File, private val platform: YomiPlatform) : MangaLoaderContext() {
    @Volatile var session: WebsiteSession? = null
    private val requestTag = ThreadLocal<Any?>()
    override fun getRequestTag(): Any? = requestTag.get()
    fun requestTagContext(value: Any?): kotlin.coroutines.CoroutineContext = requestTag.asContextElement(value)
    private val jar = ConcurrentHashMap<String, MutableList<Cookie>>()
    override val cookieJar: CookieJar = object : CookieJar {
        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            synchronized(jar) {
                val old = jar.computeIfAbsent(url.host) { mutableListOf() }
                old.removeAll { a -> cookies.any { it.name == a.name && it.domain == a.domain && it.path == a.path } || a.expiresAt <= System.currentTimeMillis() }
                old.addAll(cookies)
            }
            session?.receiveCookies(url.toString(), mapOf("Set-Cookie" to cookies.map { it.toString() }))
        }
        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            val local = synchronized(jar) { jar.values.flatten().filter { it.expiresAt > System.currentTimeMillis() && it.matches(url) } }
            val browser = session?.cookies(url.toString())?.split(';')?.mapNotNull { Cookie.parse(url, it.trim()) }.orEmpty()
            // Cookie names may legitimately repeat across paths. Merge only identical
            // cookie identities so the browser's current value replaces its local twin.
            val merged = LinkedHashMap<String, Cookie>()
            (local + browser).forEach { cookie ->
                merged[cookie.name + "\u0000" + cookie.domain + "\u0000" + cookie.path] = cookie
            }
            return merged.values.toList()
        }
    }
    override var httpClient: OkHttpClient = OkHttpClient.Builder()
        .cookieJar(cookieJar).connectTimeout(10, TimeUnit.SECONDS).readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(35, TimeUnit.SECONDS).retryOnConnectionFailure(false)
        .cache(Cache(File(root, "http"), 64L * 1024 * 1024))
        .addInterceptor { chain ->
            val req = chain.request().newBuilder().apply {
                if(chain.request().header("User-Agent") == null) header("User-Agent", getDefaultUserAgent())
            }.build()
            val response=chain.proceed(req)
            val type=response.header("Content-Type").orEmpty()
            val challenge=response.header("cf-mitigated").equals("challenge",ignoreCase=true) ||
                (type.contains("html",ignoreCase=true) && HttpClient.looksLikeChallenge(response.peekBody(32768).string()))
            if(challenge){
                response.close()
                val token=req.tag(CancellationToken::class.java)
                val bridge=session
                // Only requests carrying the originating screen's consent token may
                // open the verification browser. Background work has no such permission.
                if(req.method=="GET" && bridge!=null && token!=null && token.isInteractiveVerificationAllowed()){
                    val headers=req.headers.toMultimap().mapValues { it.value.lastOrNull().orEmpty() }
                    if(bridge.verify(req.url.toString(),headers,token)){
                        // A newly issued Cloudflare clearance can take a moment to
                        // propagate to the edge serving this request. Keep retrying this
                        // original GET briefly instead of returning a Retry screen.
                        var recoveryRetries=0
                        while(true){
                            token.throwIfCancelled()
                            val retry=chain.proceed(req.newBuilder().header("Cache-Control","no-cache").build())
                            val retryType=retry.header("Content-Type").orEmpty()
                            val stillChallenge=retry.header("cf-mitigated").equals("challenge",ignoreCase=true) ||
                                (retryType.contains("html",ignoreCase=true) && HttpClient.looksLikeChallenge(retry.peekBody(32768).string()))
                            if(!stillChallenge)return@addInterceptor retry
                            retry.close()
                            if(recoveryRetries>=3)throw YomiBrowserRequired(req.url.toString())
                            recoveryRetries++
                            try { Thread.sleep(350L * recoveryRetries) }
                            catch(e:InterruptedException){
                                Thread.currentThread().interrupt()
                                token.throwIfCancelled()
                                throw java.io.InterruptedIOException("Interrupted while waiting for verified session")
                            }
                        }
                    }
                }
                throw YomiBrowserRequired(req.url.toString())
            }
            response
        }.build()
    override fun getConfig(source: ParserSource) = platform.config(source)
    override fun getDefaultUserAgent() = session?.userAgent() ?: "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 Chrome/120.0 Mobile Safari/537.36"
    override suspend fun evaluateJs(script: String) = evaluateJs("", script)
    override suspend fun evaluateJs(baseUrl: String, script: String) = platform.evaluateJs(baseUrl, script)
    override fun redrawImageResponse(response: Response, redraw: (Bitmap) -> Bitmap) = platform.redraw(response, redraw)
    override fun createBitmap(width: Int, height: Int) = platform.bitmap(width, height)
    override fun requestBrowserAction(parser: MangaParser, url: String): Nothing = throw YomiBrowserRequired(url)
}
class YomiBrowserRequired(val page: String) : java.io.IOException("Browser action required")

/** Full upstream source catalogue; parser construction is lazy and never probes the network. */
class YomiEngine(private val root: File, platform: YomiPlatform) {
    val context = YomiContext(root, platform)
    private val parsers = ConcurrentHashMap<String, MangaParser>()
    private val adapters = ConcurrentHashMap<String, YomiSource>()
    fun parser(name: String): MangaParser = parsers.computeIfAbsent(name) { context.newParserInstance(MangaParserSource.valueOf(it)) }
    fun source(id: String): YomiSource? = adapters[id]
    fun imageBytes(sourceId: String, url: String, token: CancellationToken): ByteArray {
        val adapter = adapters[sourceId] ?: throw SourceException.unsupported("source image")
        context.session?.registerSourceHost(sourceId,url)
        return adapter.block(token) {
            val p=adapter.parser
            // Match Kotatsu's reader requests: parser headers plus an image Accept header,
            // and a source-origin Referer when the parser does not provide one. Many reader
            // CDNs reject an otherwise valid image URL when Referer is absent.
            val imageHost=runCatching { URI(url).host?.lowercase() }.getOrNull()
            val publicWebtoonHost=imageHost!=null && imageHost in setOf("www.webtoons.com","m.webtoons.com","webtoon-phinf.pstatic.net")
            val browserAgent=context.session?.userAgent()
            val imageHeaders=p.getRequestHeaders().newBuilder().apply {
                if(get("Referer").isNullOrBlank()) set("Referer","https://${p.domain}/")
                set("Accept","image/webp,image/png;q=0.9,image/jpeg,*/*;q=0.8")
                // Keep the parser's special desktop identity on the three public WEBTOON
                // hosts; elsewhere use the exact WebView agent that earned cf_clearance.
                if(!browserAgent.isNullOrBlank() && !publicWebtoonHost) set("User-Agent",browserAgent)
            }.build()
            val client=context.httpClient.newBuilder().addInterceptor(p).build()
            val call=client.newCall(Request.Builder().url(url).headers(imageHeaders).cacheControl(CacheControl.Builder().noStore().build()).tag(CancellationToken::class.java,token).build())
            val hook=Runnable { call.cancel() };token.onCancel(hook)
            try {
                val response = call.execute()
                if (!response.isSuccessful) {
                    val code = response.code
                    response.close()
                    throw SourceException.http(code, false)
                }
                val body = response.body ?: run {
                    response.close()
                    throw SourceException.format("Empty image response")
                }
                if (body.contentLength() > 25L * 1024 * 1024) {
                    response.close()
                    throw SourceException.format("Image too large")
                }
                val tileLayout = parseAsuraTileLayout(url)
                val imageResponse = if (tileLayout != null) {
                    try {
                        context.redrawImageResponse(response) { source ->
                            val tileWidth = source.width / tileLayout.columns
                            val tileHeight = source.height / tileLayout.rows
                            require(tileWidth > 0 && tileHeight > 0) { "Asura image is smaller than its tile grid" }
                            val output = context.createBitmap(tileWidth * tileLayout.columns, tileHeight * tileLayout.rows)
                            tileLayout.tiles.forEachIndexed { sourceIndex, destinationIndex ->
                                val sourceColumn = sourceIndex % tileLayout.columns
                                val sourceRow = sourceIndex / tileLayout.columns
                                val destinationColumn = destinationIndex % tileLayout.columns
                                val destinationRow = destinationIndex / tileLayout.columns
                                output.drawBitmap(
                                    source,
                                    com.kage.reader.yomi.parsers.bitmap.Rect(
                                        sourceColumn * tileWidth,
                                        sourceRow * tileHeight,
                                        (sourceColumn + 1) * tileWidth,
                                        (sourceRow + 1) * tileHeight,
                                    ),
                                    com.kage.reader.yomi.parsers.bitmap.Rect(
                                        destinationColumn * tileWidth,
                                        destinationRow * tileHeight,
                                        (destinationColumn + 1) * tileWidth,
                                        (destinationRow + 1) * tileHeight,
                                    ),
                                )
                            }
                            output
                        }
                    } catch (e: Exception) {
                        response.close()
                        throw e
                    }
                } else response
                if (imageResponse !== response) response.close()
                imageResponse.use { ready ->
                    val imageBody = ready.body ?: throw SourceException.format("Empty image response")
                    if (imageBody.contentLength() > 25L * 1024 * 1024) throw SourceException.format("Image too large")
                    val bytes = imageBody.byteStream().use { input ->
                        val out = java.io.ByteArrayOutputStream()
                        val buf = ByteArray(8192)
                        var total = 0
                        while (true) {
                            token.throwIfCancelled()
                            val n = input.read(buf)
                            if (n < 0) break
                            total += n
                            if (total > 25 * 1024 * 1024) throw SourceException.format("Image too large")
                            out.write(buf, 0, n)
                        }
                        out.toByteArray()
                    }
                    bytes
                }
            } finally { token.removeHook(hook) }
        }
    }
    fun register(registry: SourceRegistry): Map<String, Int> {
        val old=registry.infos.toList()
        fun host(u:String)=runCatching { URI(u).host?.removePrefix("www.")?.lowercase() }.getOrNull()
        val byHost=old.groupBy { host(it.baseUrl) }
        fun sourceKey(value: String) = value.replace("-", "").replace("_", "").lowercase()
        val byName=old.associateBy { sourceKey(it.id) }
        // Reserve legacy IDs that exactly identify a parser. A different parser may
        // share its host (for example KOMIKINDO_INFO redirects to MANGASUSUKU);
        // host fallback must never steal that parser's exact source ID.
        val parserKeys=MangaParserSource.entries.mapTo(HashSet()) { sourceKey(it.name) }
        val mapping=ArrayList<Map<String,String>>()
        for(s in MangaParserSource.entries) {
            // Domains are configuration, not live-site results. Instantiation makes no requests.
            val p=try{parser(s.name)}catch(e:Exception){
                registry.addProblem("Yomi parser ${s.name} initialization failed: ${e.javaClass.simpleName}: ${e.message}")
                continue
            }
            val exactMatch=byName[sourceKey(s.name)]
            val hostMatch=byHost[p.domain.removePrefix("www.").lowercase()]?.firstOrNull { candidate ->
                sourceKey(candidate.id) !in parserKeys && !adapters.containsKey(candidate.id)
            }
            val match=exactMatch ?: hostMatch
            if (match?.unsupported == true) continue
            // An explicitly registered native connector takes precedence over a
            // generic upstream parser for the same declared source.
            if (match != null && registry.getConnector(match.id) != null) {
                mapping.add(mapOf("sourceId" to match.id,"parserId" to s.name,"domain" to p.domain,
                    "broken" to s.isBroken.toString(),"registration" to "native-connector-preserved"))
                continue
            }
            val id=if(match!=null && !adapters.containsKey(match.id))match.id else "yomi_"+s.name.lowercase()
            val label=s.title+if(s.contentType==ContentType.HENTAI) " (18+)" else ""
            val info=SourceInfo.Builder(id,match?.name?.takeIf { it.isNotBlank() } ?: label)
                // The upstream parser's configured domain is the canonical current host.
                // Source JSON can lag behind redirects and renamed domains.
                .baseUrl("https://"+p.domain)
                .language(match?.language?.takeIf { it.isNotBlank() } ?: s.locale)
                .contentType(match?.contentType?.takeIf { it.isNotBlank() } ?: s.contentType.name)
                .logoAsset(match?.logoAsset).attribution(match?.attribution)
                .unsupported(match?.unsupported ?: false).note(match?.note)
                .engine("yomi-parser").connectorVersion(2)
                .verified(match?.verified == true && !s.isBroken)
                .researchStatus(if(s.isBroken) "UPSTREAM_BROKEN" else match?.researchStatus?.takeIf { it.isNotBlank() }
                    ?: "IMPLEMENTED_DEVICE_UNVERIFIED")
                .researchNote(match?.researchNote?.takeIf { it.isNotBlank() }
                    ?: "Full upstream parser implementation; registration is not a live availability claim.")
                .chapterOrder(match?.chapterOrder ?: ChapterOrder.NEWEST_FIRST)
                .capability(Capability.POPULAR).capability(Capability.DETAILS).capability(Capability.CHAPTERS).capability(Capability.PAGES).capability(Capability.FILTERS)
                .apply { if(p.filterCapabilities.isSearchSupported)capability(Capability.SEARCH);if(SortOrder.UPDATED in p.availableSortOrders)capability(Capability.LATEST) }.build()
            val adapter=YomiSource(info,s.name,this,File(root,"models"))
            adapters[id]=adapter;registry.registerConnector(adapter)
            mapping.add(mapOf("sourceId" to id,"parserId" to s.name,"domain" to p.domain,"broken" to s.isBroken.toString()))
        }
        root.mkdirs();File(root,"source-map.json").writeText(Gson().toJson(mapping))
        return mapOf("upstreamCatalogue" to MangaParserSource.entries.size,"registered" to adapters.size,"legacyRetained" to registry.working.count { it !is YomiSource })
    }
}

internal data class AsuraTileLayout(val tiles: List<Int>, val columns: Int, val rows: Int)

/** Decode and validate the optional Asura reader tile-map fragment without changing the HTTP URL. */
internal fun parseAsuraTileLayout(url: String): AsuraTileLayout? {
    val fragment = runCatching { URI(url).rawFragment }.getOrNull() ?: return null
    if (!fragment.startsWith("yomi-tiles=")) return null
    val decoded = java.net.URLDecoder.decode(fragment.substringAfter('='), Charsets.UTF_8.name())
    val json = com.google.gson.JsonParser.parseString(decoded).asJsonObject
    val columns = json.get("tileCols").asInt
    val rows = json.get("tileRows").asInt
    val tiles = json.getAsJsonArray("tiles").map { it.asInt }
    require(columns in 1..32 && rows in 1..32) { "Invalid Asura tile dimensions" }
    require(tiles.size == columns * rows) { "Asura tile map does not match its dimensions" }
    require(tiles.toSet().size == tiles.size && tiles.all { it in tiles.indices }) {
        "Asura tile map is not a complete permutation"
    }
    return AsuraTileLayout(tiles, columns, rows)
}

/** Extract ArazNovel's expiring, base64-wrapped reader image URLs after manual verification. */
internal fun parseArazNovelImageUrls(html:String,baseUrl:String):List<String> {
    fun decode(value:String):String?=runCatching {
        val bytes=runCatching { java.util.Base64.getDecoder().decode(value) }
            .recoverCatching { java.util.Base64.getUrlDecoder().decode(value) }
            .getOrElse { java.util.Base64.getMimeDecoder().decode(value) }
        String(bytes,Charsets.UTF_8)
    }.getOrNull()
    val document=org.jsoup.Jsoup.parse(html,baseUrl)
    return document.select(".ao-reader-images__img[data-src]").mapNotNull { element ->
        val proxy=decode(element.attr("data-src")) ?: return@mapNotNull null
        val proxyUrl=runCatching { proxy.toHttpUrl() }.getOrNull() ?: return@mapNotNull null
        val encodedImage=proxyUrl.queryParameter("u") ?: return@mapNotNull null
        decode(encodedImage)
    }
}

class YomiSource(private val info: SourceInfo, val parserName: String, private val engine: YomiEngine, private val modelDir: File) : AppSource {
    val parser: MangaParser get() = engine.parser(parserName)
    private val gson=com.google.gson.GsonBuilder().registerTypeAdapter(ParserSource::class.java,
        com.google.gson.JsonDeserializer<ParserSource> { json, _, _ -> MangaParserSource.valueOf(json.asString) }).create()
    private val entries=ConcurrentHashMap<String,Manga>()
    private val chapterMap=ConcurrentHashMap<String,MangaChapter>()
    private val options=ConcurrentHashMap<String,Pair<SortOrder,MangaListFilter>>()
    private val paging=ConcurrentHashMap<String,MutableMap<Int,Pair<Int,List<Manga>>>>()
    override fun getInfo()=info
    fun <T> block(token:CancellationToken, action:suspend ()->T):T {
        token.throwIfCancelled();val job=Job();val hook=Runnable { job.cancel() };token.onCancel(hook)
        try { return runBlocking(job + engine.context.requestTagContext(token)) { action() } }
        catch(e:Exception){
            if(token.isCancelled || e is CancellationException)throw SourceException.cancelled()
            if(e is SourceException)throw e
            if(e is org.jsoup.HttpStatusException)throw SourceException.http(e.statusCode,false)
            if(e is com.kage.reader.yomi.parsers.exception.AuthRequiredException)throw SourceException.http(401,false)
            if(e is com.kage.reader.yomi.parsers.exception.TooManyRequestExceptions)throw SourceException.http(429,false)
            if(e is YomiBrowserRequired)throw SourceException.http(403,true)
            if(e is java.net.UnknownHostException)throw SourceException.dns(e)
            if(e is javax.net.ssl.SSLException)throw SourceException.tls(e)
            if(e is java.net.SocketTimeoutException)throw SourceException.timeout(e)
            if(e is com.kage.reader.yomi.parsers.exception.ParseException)throw SourceException.parse("Unexpected source structure",e)
            if(e is java.io.IOException)throw SourceException.network("Source request failed",e)
            throw SourceException.parse("Source adapter failed",e)
        } finally {token.removeHook(hook)}
    }
    private fun key(id:String)=java.security.MessageDigest.getInstance("SHA-256").digest((info.id+"\n"+id).toByteArray()).joinToString("") { "%02x".format(it) }
    private fun save(m:Manga){entries[m.url]=m;modelDir.mkdirs();val file=File(modelDir,key(m.url)+".json");synchronized(modelDir.internPath()){val tmp=File(file.path+".part");tmp.writeText(gson.toJson(m));if(!tmp.renameTo(file))tmp.delete()}}
    private fun File.internPath()=absolutePath.intern()
    private fun seed(id:String):Manga {
        entries[id]?.let{return it}
        val file=File(modelDir,key(id)+".json")
        if(file.isFile)runCatching { gson.fromJson(file.readText(),Manga::class.java) }.getOrNull()?.let{entries[id]=it;return it}
        // Legacy bookmarks use source-relative IDs; only a same-origin seed is allowed.
        val uri=URI("https://"+parser.domain+"/").resolve(id)
        if(uri.host!=parser.domain || uri.scheme!="https")throw SourceException.parse("Foreign source identifier",null)
        return Manga(id=uri.toString().hashCode().toLong(),title="",altTitles=emptySet(),url=id,publicUrl=uri.toString(),rating=-1f,contentRating=null,coverUrl=null,tags=emptySet(),state=null,authors=emptySet(),source=MangaParserSource.valueOf(parserName))
    }
    private suspend fun details(id:String):Manga {val m=seed(id);if(m.chapters!=null)return m;return parser.getDetails(m).also{save(it)}}
    private suspend fun listing(page:Int,order:SortOrder,filter:MangaListFilter):PageResult<MangaEntry> {
        require(page>0)
        val query=order.name+gson.toJson(filter)
        val pages=paging.computeIfAbsent(query){ConcurrentHashMap()}
        var offset=0
        for(n in 1..page){
            val cached=pages[n]
            val models=if(cached!=null)cached.second else parser.getList(offset,order,filter).also{pages[n]=offset to it}
            if(n==page){models.forEach {save(it)};return PageResult(models.map{MangaEntry(info.id,it.url,it.title,it.coverUrl)},models.isNotEmpty())}
            if(models.isEmpty())return PageResult(emptyList(),false)
            offset+=models.size // Upstream offset contract uses item count, not guessed URL pages.
        }
        return PageResult(emptyList(),false)
    }
    private fun popularOrder()=listOf(SortOrder.POPULARITY,SortOrder.RATING,SortOrder.UPDATED).firstOrNull{it in parser.availableSortOrders} ?: parser.availableSortOrders.first()
    override fun getPopular(page:Int,token:CancellationToken)=block(token){listing(page,popularOrder(),MangaListFilter.EMPTY)}
    override fun getLatest(page:Int,token:CancellationToken)=block(token){if(SortOrder.UPDATED !in parser.availableSortOrders)throw SourceException.unsupported("latest");listing(page,SortOrder.UPDATED,MangaListFilter.EMPTY)}
    override fun search(query:String,page:Int,token:CancellationToken)=block(token){if(!parser.filterCapabilities.isSearchSupported)throw SourceException.unsupported("search");listing(page,if(SortOrder.RELEVANCE in parser.availableSortOrders)SortOrder.RELEVANCE else popularOrder(),MangaListFilter(query=query))}
    override fun getDetails(id:String,token:CancellationToken)=block(token){
        val m=details(id);MangaDetails().apply{title=m.title;coverUrl=m.largeCoverUrl?:m.coverUrl;description=m.description;alternateTitles.addAll(m.altTitles);author=m.authors.joinToString(", ");genres.addAll(m.tags.map{it.title});status=when(m.state){MangaState.ONGOING->MangaStatus.ONGOING;MangaState.FINISHED->MangaStatus.COMPLETED;else->MangaStatus.UNKNOWN}}
    }
    override fun getChapters(id:String,token:CancellationToken)=block(token){
        val cs=details(id).chapters.orEmpty().asReversed()
        cs.map{chapterMap[it.url]=it;ChapterEntry(it.url,it.title?:"Chapter ${it.number}",it.number.toDouble(),it.uploadDate)}
    }
    private fun arazNovelPageUrls(chapterPath:String,token:CancellationToken):List<String> {
        token.throwIfCancelled()
        val chapterUrl=runCatching { URI(info.baseUrl).resolve(chapterPath).toString() }.getOrDefault(chapterPath)
        engine.context.session?.registerSourceHost(info.id,chapterUrl)
        val request=Request.Builder().url(chapterUrl).headers(parser.getRequestHeaders())
            .header("Referer",info.baseUrl+"/")
            .tag(CancellationToken::class.java,token).get().build()
        val response=engine.context.httpClient.newCall(request).execute()
        response.use {
            if(!it.isSuccessful)throw SourceException.http(it.code,false)
            val html=it.body?.string() ?: throw SourceException.parse("The source returned an empty reader page",null)
            if(HttpClient.looksLikeChallenge(html))throw YomiBrowserRequired(chapterUrl)
            val urls=parseArazNovelImageUrls(html,it.request.url.toString())
            if(urls.isEmpty())throw SourceException.parse("The source returned no reading pages for this chapter",null)
            return urls
        }
    }
    override fun getPages(id:String,chapterId:String,token:CancellationToken)=block(token){
        var manga=details(id)
        var chapter=chapterMap[chapterId] ?: manga.chapters?.firstOrNull{it.url==chapterId}
        if(chapter==null){
            // A chapter may be opened from a restored details screen after the in-memory
            // chapter map has been lost. Refresh the source model once before declaring it missing.
            manga=parser.getDetails(seed(id)).also{save(it)}
            manga.chapters.orEmpty().forEach{chapterMap[it.url]=it}
            chapter=chapterMap[chapterId]
        }
        val selected=chapter ?: throw SourceException.parse("Chapter not present in the refreshed source chapter list",null)
        val urls=if(info.id=="araznovel" || parserName=="ARAZNOVEL") {
            // ArazNovel's upstream parser tries to pass Turnstile in a hidden WebView.
            // Yomi instead relies on the shared, user-operated BrowserSessions WebView,
            // then reads the already-verified HTML directly through the shared OkHttp jar.
            arazNovelPageUrls(selected.url,token)
        } else {
            val pages=parser.getPages(selected)
            if(pages.isEmpty())throw SourceException.parse("The source returned no reading pages for this chapter",null)
            pages.map{page->parser.getPageUrl(page)}
        }
        val result=urls.filter{url->
            runCatching { val u=URI(url); (u.scheme=="https" || u.scheme=="http") && !u.host.isNullOrBlank() }.getOrDefault(false)
        }
        if(result.isEmpty())throw SourceException.parse("The source returned no valid reading image URLs",null)
        result
    }
    override fun getImageHeaders():Map<String,String> {
        val headers=parser.getRequestHeaders().newBuilder().apply {
            if(get("Referer").isNullOrBlank()) set("Referer","https://${parser.domain}/")
            set("Accept","image/webp,image/png;q=0.9,image/jpeg,*/*;q=0.8")
        }.build()
        // Headers.toMultimap() may expose normalized/lowercase keys depending on
        // the OkHttp version. The app consumes this map using the canonical
        // HTTP header spelling, so publish Referer and Accept explicitly.
        val result=headers.toMultimap().entries.associate { (name,values) -> name to values.last() }.toMutableMap()
        val referer=headers["Referer"] ?: "https://${parser.domain}/"
        result.entries.removeAll { it.key.equals("Referer",ignoreCase=true) || it.key.equals("Accept",ignoreCase=true) }
        result["Referer"]=referer
        result["Accept"]="image/webp,image/png;q=0.9,image/jpeg,*/*;q=0.8"
        result["X-Yomi-Source"]=info.id
        return result
    }
    override fun getCatalogueOptions(token:CancellationToken)=block(token){
        val result=ArrayList<CatalogueOption>()
        parser.availableSortOrders.forEach{val id="yomi-sort:"+it.name;options[id]=it to MangaListFilter.EMPTY;result.add(CatalogueOption(it.name.replace('_',' '),id,CatalogueOption.Kind.SORT))}
        parser.getFilterOptions().availableTags.forEach{val id="yomi-tag:"+it.key;options[id]=popularOrder() to MangaListFilter(tags=setOf(it));result.add(CatalogueOption(it.title,id,CatalogueOption.Kind.GENRE))};result
    }
    override fun browseOption(url:String,page:Int,token:CancellationToken)=block(token){val o=options[url] ?: throw SourceException.parse("Unknown source option",null);listing(page,o.first,o.second)}
    fun faviconCandidates(size:Int,token:CancellationToken):List<String> = block(token){
        var fav=parser.getFavicons();val result=ArrayList<String>();while(fav.isNotEmpty()){val icon=fav.find(size)?:break;result.add(icon.url);fav-=icon};result
    }
}

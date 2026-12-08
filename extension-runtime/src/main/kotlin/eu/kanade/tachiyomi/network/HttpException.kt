package eu.kanade.tachiyomi.network
class HttpException @JvmOverloads constructor(val code:Int, val captcha:Boolean=false):java.io.IOException("HTTP $code")

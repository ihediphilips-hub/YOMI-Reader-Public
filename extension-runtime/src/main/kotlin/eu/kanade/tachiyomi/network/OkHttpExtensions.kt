package eu.kanade.tachiyomi.network
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer
import okhttp3.*
import rx.Observable
import rx.subscriptions.Subscriptions
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
fun Call.asObservable(): Observable<Response> = Observable.create { sub ->
 val call=clone();sub.add(Subscriptions.create { call.cancel() })
 try { val response=call.execute();if(!sub.isUnsubscribed){sub.onNext(response);sub.onCompleted()}else response.close() } catch(e:Exception){if(!sub.isUnsubscribed)sub.onError(e)}
}
fun Call.asObservableSuccess(): Observable<Response> = asObservable().map { r -> if(!r.isSuccessful){val code=r.code;r.close();throw HttpException(code)};r }
suspend fun Call.await(): Response = suspendCancellableCoroutine { continuation ->
 continuation.invokeOnCancellation { cancel() }
 enqueue(object:Callback {
  override fun onFailure(call:Call,e:IOException){if(continuation.isActive)continuation.resumeWithException(e)}
  override fun onResponse(call:Call,response:Response){if(continuation.isActive)continuation.resume(response)else response.close()}
 })
}
suspend fun Call.awaitSuccess():Response {val r=await();if(!r.isSuccessful){val code=r.code;r.close();throw HttpException(code)};return r}
inline fun <reified T> Response.parseAs(json:Json=Json { ignoreUnknownKeys=true }):T = use { json.decodeFromString<T>(body.string()) }
fun <T> Response.parseAs(serializer:DeserializationStrategy<T>,json:Json):T=use { json.decodeFromString(serializer,body.string()) }
interface ProgressListener {fun update(bytesRead:Long,contentLength:Long,done:Boolean)}
fun OkHttpClient.newCachelessCallWithProgress(request:Request,listener:ProgressListener,existingSize:Long=0):Call {
 val b=request.newBuilder().cacheControl(CacheControl.FORCE_NETWORK);if(existingSize>0)b.header("Range","bytes=$existingSize-");return newCall(b.build())
}

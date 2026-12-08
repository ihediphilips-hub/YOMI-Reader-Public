package tachiyomi.core.common.util.lang
import kotlinx.coroutines.suspendCancellableCoroutine
import rx.Observable
import rx.Single
import rx.Subscriber
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
suspend fun <T> Observable<T>.awaitSingle():T=suspendCancellableCoroutine { c ->
 val s=object:Subscriber<T>() {var value:T?=null;var count=0
 override fun onNext(t:T){value=t;count++}
 override fun onCompleted(){if(c.isActive){if(count==1){@Suppress("UNCHECKED_CAST") c.resume(value as T)}else c.resumeWithException(IllegalStateException("Expected one result"))}}
 override fun onError(t:Throwable){if(c.isActive)c.resumeWithException(t)} }
 c.invokeOnCancellation { s.unsubscribe() };subscribe(s)
}

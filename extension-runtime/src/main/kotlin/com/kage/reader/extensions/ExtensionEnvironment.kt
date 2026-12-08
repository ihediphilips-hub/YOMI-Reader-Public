package com.kage.reader.extensions
import android.content.Context
import android.app.Application
import eu.kanade.tachiyomi.network.NetworkHelper
import kotlinx.serialization.json.Json
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.addSingleton
object ExtensionEnvironment {
 @JvmStatic @Synchronized fun initialize(context:Context){
  val app = context.applicationContext ?: context
  try {
   val pkg = app.packageManager.getPackageInfo(app.packageName, 0)
   eu.kanade.tachiyomi.AppInfo.initialize(pkg.versionCode, pkg.versionName ?: "0.7.19")
  } catch (_: Exception) { /* JVM stubs have no PackageManager. */ }
  Injekt.addSingleton<Context>(app)
  if (app is Application) Injekt.addSingleton<Application>(app)
  Injekt.addSingleton<NetworkHelper>(NetworkHelper(app))
  Injekt.addSingleton<Json>(Json { ignoreUnknownKeys=true;isLenient=true })
 }
}

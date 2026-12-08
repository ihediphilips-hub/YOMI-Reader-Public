package eu.kanade.tachiyomi

/** Host information used by extension user agents. */
object AppInfo {
 @Volatile private var code: Int = 40
 @Volatile private var version: String = "0.7.24"
 @JvmStatic fun initialize(versionCode: Int, versionName: String) { code = versionCode; version = versionName }
 fun getVersionCode(): Int = code
 fun getVersionName(): String = version
}

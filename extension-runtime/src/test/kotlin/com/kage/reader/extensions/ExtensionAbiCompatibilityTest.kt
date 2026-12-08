package com.kage.reader.extensions

import eu.kanade.tachiyomi.AppInfo
import eu.kanade.tachiyomi.source.ConfigurableSource
import kotlinx.serialization.internal.GeneratedSerializer
import org.junit.Assert.*
import org.junit.Test

/** JVM API checks. The final APK must separately pass inherited-default DEX auditing. */
class ExtensionAbiCompatibilityTest {
 @Test fun hostVersionAndLegacyJsoupSignaturesAvailable() {
  assertEquals(40, AppInfo.getVersionCode())
  assertEquals("0.7.24", AppInfo.getVersionName())
  val helpers = Class.forName("eu.kanade.tachiyomi.util.JsoupExtensionsKt")
  assertNotNull(helpers.getMethod("asJsoup", okhttp3.Response::class.java))
  assertNotNull(helpers.getMethod("asJsoup", okhttp3.Response::class.java, String::class.java))
  assertTrue(helpers.methods.any { it.name == "asJsoup\$default" })
  assertTrue(kotlinx.coroutines.Job::class.java.methods.any { it.name == "cancel\$default" })
  assertTrue(Class.forName("kotlinx.coroutines.BuildersKt").methods.any { it.name == "runBlockingK\$default" })
 }
 @OptIn(kotlinx.serialization.InternalSerializationApi::class)
 @Test fun independentlyLoadedClassesMustInheritInterfaceDefaults() {
  assertTrue(GeneratedSerializer::class.java.getMethod("typeParametersSerializers").isDefault)
  assertTrue(ConfigurableSource::class.java.getMethod("getSourcePreferences").isDefault)
 }
}

import java.util.Properties

plugins { id("com.android.application"); kotlin("android") }

val ksProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

android {
  namespace = "com.hima.files"
  compileSdk = 34
  defaultConfig { applicationId = "com.hima.files"; minSdk = 26; targetSdk = 34; versionCode = 28; versionName = "1.7.3" }
  signingConfigs { create("release") {
      storeFile = file("../" + (ksProps.getProperty("storeFile") ?: "keystore/fm-release.jks"))
      storePassword = ksProps.getProperty("storePassword") ?: ""
      storeType = ksProps.getProperty("storeType") ?: "jks"
      keyAlias = ksProps.getProperty("keyAlias") ?: "fm"
      keyPassword = ksProps.getProperty("keyPassword") ?: ""
  } }
  buildTypes { release { isMinifyEnabled = false; isShrinkResources = false; signingConfig = signingConfigs.getByName("release") } }
  compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
  buildFeatures { buildConfig = true }
  kotlinOptions { jvmTarget = "17" }
  lint { checkReleaseBuilds = false; abortOnError = false }
  testOptions {
      unitTests.isIncludeAndroidResources = true
      unitTests.isReturnDefaultValues = true
      unitTests.all {
          it.systemProperty("robolectric.graphicsMode", "NATIVE")
          it.environment("LANG", "C.UTF-8")
          it.environment("LC_ALL", "C.UTF-8")
          // the suite outgrew one default-heap executor (exit 137): fork per class, bounded heap
          it.maxHeapSize = "768m"
      }
  }
}
dependencies {
  implementation("androidx.appcompat:appcompat:1.7.0")
  implementation("com.google.android.material:material:1.12.0")
  implementation("androidx.recyclerview:recyclerview:1.3.2")
  implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
  implementation("androidx.media3:media3-exoplayer:1.3.1")
  implementation("androidx.media3:media3-ui:1.3.1")
  testImplementation("junit:junit:4.13.2")
  testImplementation("org.robolectric:robolectric:4.14.1")
  testImplementation("org.robolectric:nativeruntime-dist-compat:1.0.16")
}

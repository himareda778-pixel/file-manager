import java.util.Properties

plugins { id("com.android.application"); kotlin("android") }

val ksProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

android {
  namespace = "com.hima.files"
  compileSdk = 34
  defaultConfig { applicationId = "com.hima.files"; minSdk = 26; targetSdk = 34; versionCode = 1; versionName = "1.0" }
  signingConfigs { create("release") {
      storeFile = file("../" + (ksProps.getProperty("storeFile") ?: "keystore/fm-release.jks"))
      storePassword = ksProps.getProperty("storePassword") ?: ""
      keyAlias = ksProps.getProperty("keyAlias") ?: "fm"
      keyPassword = ksProps.getProperty("keyPassword") ?: ""
  } }
  buildTypes { release { isMinifyEnabled = false; isShrinkResources = false; signingConfig = signingConfigs.getByName("release") } }
  compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
  kotlinOptions { jvmTarget = "17" }
  lint { checkReleaseBuilds = false; abortOnError = false }
}
dependencies {
  implementation("androidx.appcompat:appcompat:1.7.0")
  implementation("com.google.android.material:material:1.12.0")
  implementation("androidx.recyclerview:recyclerview:1.3.2")
  implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
}

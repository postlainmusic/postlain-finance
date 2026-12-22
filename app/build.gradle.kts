plugins {
 id("com.android.application")
 id("org.jetbrains.kotlin.android")
 id("org.jetbrains.kotlin.plugin.compose")
}
android {
 namespace = "com.postlain.finance"
 compileSdk = 35
 val apiUrl = (project.findProperty("apiBaseUrl") as? String)
  ?.takeIf { it.isNotBlank() }
  ?: "https://postlain-finance.postlain-music.workers.dev"
 val code = System.getenv("FINANCE_CODE")?.toInt() ?: 26
 defaultConfig {
  applicationId = "com.postlain.finance.family"
  minSdk = 26
  targetSdk = 35
  versionCode = code
  versionName = "5.0." + (code - 26).coerceAtLeast(0)
  buildConfigField("String", "API_BASE_URL", "\"$apiUrl\"")
 }
 compileOptions {
   sourceCompatibility = JavaVersion.VERSION_17
   targetCompatibility = JavaVersion.VERSION_17
 }
 kotlinOptions { jvmTarget = "17" }
 buildFeatures {
  compose = true
  buildConfig = true
 }
}
dependencies {
 implementation("com.google.mlkit:text-recognition:16.0.1")
 implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.9.0")
 implementation("androidx.work:work-runtime-ktx:2.10.0")
 implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
 implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
 implementation(platform("androidx.compose:compose-bom:2024.12.01"))
 implementation("androidx.activity:activity-compose:1.10.0")
 implementation("androidx.compose.material3:material3")
 implementation("androidx.compose.material:material-icons-extended")
 implementation("androidx.compose.ui:ui")
 implementation("androidx.compose.ui:ui-tooling-preview")
 debugImplementation("androidx.compose.ui:ui-tooling")
}

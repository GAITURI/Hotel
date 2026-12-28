import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.google.gms.google.services)
}

// The RapidAPI key must NOT live in source control. Put it in local.properties:
//   RAPIDAPI_KEY=xxxxxxxx
// (or export RAPIDAPI_KEY in CI).
val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
val rapidApiKey: String = localProps.getProperty("RAPIDAPI_KEY") ?: System.getenv("RAPIDAPI_KEY") ?: ""
val stripePublishableKey: String =
    localProps.getProperty("STRIPE_PUBLISHABLE_KEY")
        ?: System.getenv("STRIPE_PUBLISHABLE_KEY")
        ?: ""
val PAYMENTS_API_BASE_URL: String =localProps.getProperty("PAYMENTS_API_BASE_URL")
    ?:System.getenv("PAYMENTS_API_BASE_URL")
    ?:""
android {
    namespace = "com.example.hotel"
    compileSdk = 35
    buildToolsVersion = "35.0.1"

    defaultConfig {
        applicationId = "com.example.hotel"
        minSdk = 24
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "RAPIDAPI_KEY", "\"$rapidApiKey\"")
        buildConfigField("String", "RAPIDAPI_HOST", "\"burgers-hub.p.rapidapi.com\"")
        buildConfigField(
            "String",
            "STRIPE_PUBLISHABLE_KEY",
            "\"$stripePublishableKey\""
        )
        buildConfigField("String", "PAYMENTS_API_BASE_URL",
            "\"$PAYMENTS_API_BASE_URL\"")
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    kotlinOptions { jvmTarget = "11" }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(project(":shared"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)

    // Networking: Retrofit + OkHttp (unchanged choice), now behind shared repository interfaces
    implementation(libs.retrofit)
    implementation(libs.converter.gson)
    implementation(libs.gson)
    implementation(libs.okhttp)
    implementation(libs.logging.interceptor)

    // Images: Glide on OkHttp (unchanged choice); Compose side lives in :shared/androidMain
    implementation(libs.glide)
    implementation(libs.okhttp3.integration)
    ksp(libs.glide.ksp)

    // Firebase (auth, realtime database orders, FCM)
    implementation(libs.firebase.auth)
    implementation(libs.firebase.database.ktx)
    implementation(libs.firebase.messaging)
    implementation(libs.play.services.base)
    implementation(libs.kotlinx.coroutines.play.services)

    //stripe
    implementation(libs.stripe.android)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
}

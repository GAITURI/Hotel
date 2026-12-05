


plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.google.gms.google.services)
    alias(libs.plugins.kotlin.parcelize)
    alias(libs.plugins.room)
    id("org.jetbrains.kotlin.kapt")

}

android {
    namespace = "com.example.hotel"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.example.hotel"
        minSdk = 24
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "HOTEL_API_BASE_URL", "\"https://burgers-hub.p.rapidapi.com/burgers/\"")

    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    kotlinOptions {
        jvmTarget = "11"
    }
    room {
        schemaDirectory("$projectDir/schemas")
    }

    buildFeatures {
         buildConfig=true
        compose = true
        dataBinding = true  // ✅ Use dataBinding instead of viewBinding (if needed)
        viewBinding= true
    }
    dependenciesInfo {
        includeInApk = true
        includeInBundle = true
    }
    buildToolsVersion = "35.0.1"
    testOptions{
        unitTests{
            isIncludeAndroidResources= true
        }
    }
}

dependencies {
    implementation(project(":shared"))
    implementation(libs.kotlinx.coroutines.play.services)
    implementation(libs.material)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.material3)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.activity)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.compose.material.material)
    implementation(libs.androidx.work.runtime.ktx)

    // UI & Network
    implementation(libs.floatingsearchview)
    implementation(libs.retrofit)
    implementation(libs.gson)
    implementation(libs.converter.gson)
    implementation(libs.okhttp)
    implementation(libs.logging.interceptor)
    implementation(libs.glide)
    implementation(libs.okhttp3.integration)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    implementation(libs.volley)
    implementation(libs.firebase.database.ktx)
    implementation(libs.litert.metadata)
    implementation(libs.play.services.base)
    implementation(libs.firebase.messaging)
    implementation(libs.androidx.espresso.core)
    annotationProcessor(libs.androidx.room.compiler)
    annotationProcessor(libs.glide.compiler)
    kapt(libs.androidx.room.compiler)
    kapt(libs.glide.compiler)

    // Firebase
    implementation(libs.firebase.auth)

    // UI Extras
    implementation(libs.circleimageview)
    implementation(libs.android.gif.drawable)
    implementation (libs.lottie)

    // Lifecycle & ViewModel
    implementation(libs.androidx.lifecycle.livedata.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.fragment.ktx)

    // ✅ Explicitly add Data Binding Runtime (tovoid version mismatch)
    implementation(libs.androidx.databinding.runtime)

    // Testing a
    implementation(libs.androidx.runner)
    implementation(libs.car.ui.lib)
    implementation(libs.picasso)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)

//    roboelectric
    testImplementation(libs.robolectric)
    testImplementation(libs.mockk)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(libs.google.truth)
}


// ✅ Force consistent versions to avoid duplicates
configurations.all {
    resolutionStrategy {
        eachDependency {
            if (requested.group == "androidx.databinding" && requested.name == "baseLibrary") {
                // Exclude baseLibrary from all dependencies
                exclude(group = "androidx.databinding", module = "baseLibrary")
                        when (requested.name) {
                            "databinding-common" -> useVersion("8.8.0")
                            "databinding-runtime" -> useVersion("8.8.0")
                            "databinding-compiler" -> useVersion("8.8.0")

                        }


            }

        }
    }
}
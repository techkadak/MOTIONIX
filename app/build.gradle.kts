plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

// Optional Firebase: activates cleanly only when owner supplies app/google-services.json in Phase 11.
val firebaseJson = file("google-services.json")
val firebaseEnabled = firebaseJson.exists()
if (firebaseEnabled) {
    apply(plugin = "com.google.gms.google-services")
}

fun gradleProp(name: String, defaultValue: String): String =
    (project.findProperty(name) as String?)?.takeIf { it.isNotBlank() } ?: defaultValue

val releaseKsPath: String? = System.getenv("MOTIONIX_KEYSTORE_PATH")
val hasReleaseSigning = releaseKsPath != null && file(releaseKsPath).exists()

android {
    namespace = "com.motionix.studio"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.motionix.studio"
        minSdk = 26
        targetSdk = 34
        versionCode = gradleProp("VERSION_CODE", "10000").toInt()
        versionName = gradleProp("VERSION_NAME", "1.0.0")

        buildConfigField("String", "GITHUB_OWNER", "\"${gradleProp("MOTIONIX_GITHUB_OWNER", "techkadak")}\"")
        buildConfigField("String", "GITHUB_REPO", "\"${gradleProp("MOTIONIX_GITHUB_REPO", "MOTIONIX")}\"")
        buildConfigField("boolean", "FIREBASE_ENABLED", firebaseEnabled.toString())

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables { useSupportLibrary = true }
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(releaseKsPath!!)
                storePassword = System.getenv("MOTIONIX_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("MOTIONIX_KEY_ALIAS")
                keyPassword = System.getenv("MOTIONIX_KEY_PASSWORD")
                enableV1Signing = true
                enableV2Signing = true
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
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

    packaging {
        resources {
            excludes += listOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "META-INF/*.version"
            )
        }
    }

    lint {
        disable += "InvalidFragmentVersionForActivityResult"
        abortOnError = false
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:projectmodel"))
    implementation(project(":core:database"))
    implementation(project(":core:storage"))
    implementation(project(":core:designsystem"))
    implementation(project(":core:auth"))
    implementation(project(":core:updater"))
    implementation(project(":engine:timeline"))
    implementation(project(":engine:media"))
    implementation(project(":engine:rendering"))
    implementation(project(":engine:audio"))
    implementation(project(":engine:ai"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.compose.material3.window.size)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.coil.compose)
    implementation(libs.lottie.compose)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    if (firebaseEnabled) {
        implementation(platform(libs.firebase.bom))
        implementation(libs.firebase.auth)
        implementation(libs.androidx.credentials)
        implementation(libs.androidx.credentials.play.services)
        implementation(libs.google.id)
    }

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.androidx.test.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}

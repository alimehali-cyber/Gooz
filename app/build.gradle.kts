plugins { id("com.android.application"); kotlin("android") }

// Release signing is opt-in through the environment. Without these variables the release
// build is produced WITHOUT a signature and cannot be installed from an app store; CI only
// builds the FOSS debug variant. See README.md ("Release builds").
val releaseKeystorePath: String? = System.getenv("ANANAS_KEYSTORE_PATH")
val hasReleaseKeystore = !releaseKeystorePath.isNullOrBlank() && file(releaseKeystorePath).isFile

android {
    namespace = "ir.ananas.app"
    compileSdk = 35
    defaultConfig {
        applicationId = "ir.ananas.app"
        minSdk = 24
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }

    signingConfigs {
        if (hasReleaseKeystore) {
            create("release") {
                storeFile = file(releaseKeystorePath!!)
                storePassword = System.getenv("ANANAS_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("ANANAS_KEY_ALIAS")
                keyPassword = System.getenv("ANANAS_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = if (hasReleaseKeystore) signingConfigs.getByName("release") else null
        }
    }
    flavorDimensions += "distribution"
    productFlavors {
        // Store tooling differs per artifact (T09); until SDKs exist the three variants are
        // intentionally identical, so a shared loop keeps them in lockstep (audit G-082).
        listOf("foss", "bazaar", "myket").forEach { name -> create(name) { dimension = "distribution" } }
    }
}
kotlin { jvmToolchain(17) }
dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:engine"))
    implementation(project(":core:text"))
    implementation(project(":core:content"))
    implementation(project(":core:data"))
}

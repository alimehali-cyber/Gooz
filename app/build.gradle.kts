plugins { id("com.android.application"); kotlin("android") }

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
    buildFeatures { buildConfig = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    buildTypes { release { isMinifyEnabled = true; proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro") } }
    flavorDimensions += "distribution"
    productFlavors {
        create("foss") { dimension = "distribution"; buildConfigField("boolean", "SDK_FEATURES", "false") }
        create("bazaar") { dimension = "distribution"; buildConfigField("boolean", "SDK_FEATURES", "true") }
        create("myket") { dimension = "distribution"; buildConfigField("boolean", "SDK_FEATURES", "true") }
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

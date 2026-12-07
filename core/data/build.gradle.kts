plugins { id("com.android.library"); kotlin("android") }

android {
    namespace = "ir.ananas.data"
    compileSdk = 35
    defaultConfig { minSdk = 24 }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
kotlin { jvmToolchain(17) }
dependencies { implementation(project(":core:model")) }

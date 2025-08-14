 plugins {
     id("com.android.application")
     kotlin("android")
 }
 
 android {
     namespace = "io.github.longpressrecents"
     compileSdk = 35
 
     defaultConfig {
         applicationId = "io.github.longpressrecents"
         minSdk = 26
         targetSdk = 35
         versionCode = 1
         versionName = "1.0.0"
     }
 
     buildTypes {
         release {
             isMinifyEnabled = false
             proguardFiles(
                 getDefaultProguardFile("proguard-android-optimize.txt"),
                 "proguard-rules.pro"
             )
         }
         debug {
             isMinifyEnabled = false
         }
     }
 
     packaging {
         resources {
             excludes += setOf("META-INF/*")
         }
     }
 
     compileOptions {
         sourceCompatibility = JavaVersion.VERSION_17
         targetCompatibility = JavaVersion.VERSION_17
     }
     kotlinOptions {
         jvmTarget = "17"
     }
 }
 
 dependencies {
     compileOnly("de.robv.android.xposed:api:82")
     implementation("androidx.annotation:annotation:1.8.0")
 }



import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.dsl.CommonExtension
import com.android.build.api.dsl.LibraryExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinAndroidProjectExtension

plugins {
  alias(libs.plugins.android.application) apply false
  alias(libs.plugins.android.library) apply false
  alias(libs.plugins.kotlin.parcelize) apply false
  alias(libs.plugins.kotlin.compose) apply false
  alias(libs.plugins.kotlin.serialization) apply false
  alias(libs.plugins.aboutlibraries) apply false
  alias(libs.plugins.navigation.safeargs) apply false
}

fun CommonExtension.configureCommonAndroid() {
  compileSdk {
    version = release(37) {
      minorApiLevel = 1
    }
  }

  defaultConfig.apply {
    minSdk = 26
  }

  compileOptions.apply {
    sourceCompatibility = JavaVersion.VERSION_21
    targetCompatibility = JavaVersion.VERSION_21
  }
}

subprojects {
  plugins.withId("com.android.application") {
    extensions.configure<ApplicationExtension> {
      configureCommonAndroid()

      defaultConfig {
        targetSdk = 37
        versionCode = 201
        versionName = "2.0.1"
      }
    }
  }

  plugins.withId("com.android.library") {
    extensions.configure<LibraryExtension> {
      configureCommonAndroid()
    }
  }
}

tasks.register<Delete>("clean") {
  delete(rootProject.layout.buildDirectory)
}

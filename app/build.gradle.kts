import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.parcelize)
    alias(libs.plugins.navigation.safeargs)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.aboutlibraries)
}

android {
    namespace = "com.teixeira.vcspace"
    ndkVersion = "30.0.16248370"

    androidResources {
        generateLocaleConfig = true
    }

    defaultConfig {
        applicationId = "com.teixeira.vcspace"

        vectorDrawables.useSupportLibrary = true

        ndk {
            abiFilters += listOf("arm64-v8a", "x86_64")
        }

        val githubToken = getSecretProperty("VCSPACE_TOKEN")
        val clientId = getSecretProperty("CLIENT_ID")
        val clientSecret = getSecretProperty("CLIENT_SECRET")
        val callbackUrl = getSecretProperty("OAUTH_REDIRECT_URL")

        buildConfigField("String", "GITHUB_TOKEN", "\"$githubToken\"")
        buildConfigField("String", "CLIENT_ID", "\"$clientId\"")
        buildConfigField("String", "CLIENT_SECRET", "\"$clientSecret\"")
        buildConfigField("String", "OAUTH_REDIRECT_URL", "\"$callbackUrl\"")

        externalNativeBuild {
            cmake {
                cppFlags += "-std=c++20"
            }
        }
    }

    signingConfigs {
        create("general") {
            storeFile = file("test.keystore")
            keyAlias = "test"
            keyPassword = "teixeira0x"
            storePassword = "teixeira0x"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("general")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            applicationIdSuffix = ".debug"
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("general")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        isCoreLibraryDesugaringEnabled = true
    }

    packaging {
        resources.excludes.addAll(
            listOf(
                "META-INF/README.md",
                "META-INF/CHANGES",
                "META-INF/INDEX.LIST",
                "META-INF/DEPENDENCIES",
                "bundle.properties",
                "plugin.properties"
            )
        )

        jniLibs {
            useLegacyPackaging = true
        }
    }

    lint {
        abortOnError = false
        disable += listOf("MaterialDesignInsteadOrbitDesign")
    }

    buildFeatures {
        viewBinding = true
        buildConfig = true
        compose = true
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.31.6"
        }
    }
}

configurations.all {
    exclude(group = "org.jetbrains.kotlin", module = "kotlin-android-extensions-runtime")
}

dependencies {
    implementation(fileTree(mapOf("dir" to "libs", "include" to listOf("*.jar"))))

    implementation(libs.androidx.annotation)
    implementation(libs.androidx.documentfile)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.core)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.fragment.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.datastore.prefs)
    implementation(libs.androidx.preference)
    implementation(libs.androidx.webkit)
    implementation(libs.androidx.browser)
    coreLibraryDesugaring(libs.androidx.desugar)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.viewbinding)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.compose.preference.library)
    implementation(libs.compose.markdown)
    implementation(libs.konfetti.compose)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.androidsvg)
    implementation(libs.aboutlibraries.core)
    implementation(libs.aboutlibraries.compose.m3)

    implementation(libs.google.material)
    implementation(libs.google.guava)
    implementation(libs.google.accompanist.permissions)

    implementation(libs.androidx.nav.fragment)
    implementation(libs.androidx.nav.ui)
    implementation(libs.androidx.nav.dynamic.features)
    implementation(libs.androidx.navigation.compose)

    implementation(libs.common.editor)
    implementation(libs.common.editor.lsp)
    implementation(libs.common.editor.textmate)
    implementation(libs.common.editor.treesitter)

    implementation(libs.android.tree.sitter)
    implementation(libs.tree.sitter.java)
    implementation(libs.org.eclipse.jgit)
    implementation(libs.org.eclipse.lsp4j)
    implementation(libs.org.eclipse.lsp4j.jsonrpc)
    implementation(libs.common.terminal.view)
    implementation(libs.common.terminal.emulator)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.okhttp)
    implementation(libs.nanohttpd)

    implementation(libs.common.utilcode)
    implementation(libs.common.eventbus)
    implementation(libs.common.p7zip)

    implementation(project(":core:common"))
    implementation(project(":core:resources"))
    implementation(project(":feature:editor"))
    implementation(project(":feature:preferences"))
    implementation(project(":feature:plugins"))

    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    debugImplementation(libs.common.leakcanary)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)
}

private fun getSecretProperty(name: String): String {
    val file = rootProject.file("token.properties")
    if (!file.exists()) return ""

    return Properties().apply {
        file.inputStream().use { load(it) }
    }.getProperty(name, "")
}

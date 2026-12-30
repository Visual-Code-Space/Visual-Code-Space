plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.teixeira.vcspace.common"

    buildFeatures {
        buildConfig = true
    }
}

dependencies {
    implementation(projects.core.resources)

    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.preference)
    implementation(libs.androidx.security.crypto)

    implementation(libs.google.material)

    implementation(libs.common.utilcode)
    implementation(libs.termux.app.termux.shared)
}

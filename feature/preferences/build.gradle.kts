plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.teixeira.vcspace.preferences"

    buildFeatures {
        viewBinding = true
    }
}

dependencies {
    implementation(projects.core.common)
    implementation(projects.core.resources)

    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.preference)
    implementation(libs.google.material)
}

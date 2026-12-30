plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.teixeira.vcspace.resources"

    buildFeatures {
        viewBinding = true
    }
}

dependencies {
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.preference)
    implementation(libs.google.material)
    implementation(libs.androidx.nav.fragment)
    implementation(libs.androidx.nav.ui)
}

plugins {
    alias(libs.plugins.myapps.android.application)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.slowhate.workcalendar"
    defaultConfig {
        applicationId = "com.slowhate.workcalendar"
    }
}

dependencies {
    implementation(libs.androidx.compose.foundation.layout)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(project(":core"))
    implementation(project(":sync"))
    implementation(project(":icons"))
    implementation(libs.androidx.work.runtime.ktx)
}

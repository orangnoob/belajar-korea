plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "id.orangnoob.hangeul"
    compileSdk = 35
    defaultConfig {
        applicationId = "id.orangnoob.hangeul"
        minSdk = 26
        targetSdk = 35
        versionCode = providers.gradleProperty("VERSION_CODE").orElse("1").get().toInt()
        versionName = providers.gradleProperty("VERSION_NAME").orElse("0.1.0-dev").get()
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("debug")
            isMinifyEnabled = false
        }
    }
}
dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.core:core-splashscreen:1.0.1")
    implementation("androidx.activity:activity-ktx:1.10.0")
}

val syncWebsiteAsset by tasks.registering {
    val sourceWebsite = rootProject.projectDir.parentFile.resolve("Korea.html")
    val androidBridge = layout.projectDirectory.file("src/main/assets/android-bridge.js")
    val bundledWebsite = layout.projectDirectory.file("src/main/assets/Korea.html")

    inputs.file(sourceWebsite)
    inputs.file(androidBridge)
    outputs.file(bundledWebsite)
    outputs.upToDateWhen { false }

    doLast {
        val html = sourceWebsite.readText()
        val bridge = androidBridge.asFile.readText()
        check(html.contains("<script>")) { "Korea.html does not contain its application script." }
        bundledWebsite.asFile.writeText(
            html.replaceFirst("<script>", "<script>\n$bridge\n</script>\n<script>")
        )
    }
}

tasks.named("preBuild").configure {
    dependsOn(syncWebsiteAsset)
}

import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}
val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) keystorePropertiesFile.inputStream().use { load(it) }
}
fun keystoreProperty(name: String): String = keystoreProperties.getProperty(name)
    ?: throw GradleException("keystore.properties no define la clave '$name'. Revise keystore.properties.example.")
val requireKeystoreProperties = tasks.register("requireKeystoreProperties") {
    doLast {
        if (!keystorePropertiesFile.exists()) {
            throw GradleException(
                "Falta keystore.properties en ${rootProject.projectDir}. " +
                    "Copie keystore.properties.example a keystore.properties y complete los datos del keystore de release."
            )
        }
    }
}
tasks.matching { it.name == "preReleaseBuild" }.configureEach { dependsOn(requireKeystoreProperties) }
android {
    namespace = "com.dreamteam.safebus"
    compileSdk { version = release(37) }
    defaultConfig {
        applicationId = "com.dreamteam.safebus"
        minSdk = 26
        targetSdk = 37
        versionCode = 3
        versionName = "0.1.2"
        buildConfigField("boolean", "ALLOW_SCREEN_CAPTURE", providers.gradleProperty("safebusAllowScreenCapture").map { it.equals("true", ignoreCase = true) }.orElse(false).get().toString())
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true; buildConfig = true }
    signingConfigs {
        if (keystorePropertiesFile.exists()) {
            create("release") {
                storeFile = rootProject.file(keystoreProperty("storeFile"))
                storePassword = keystoreProperty("storePassword")
                keyAlias = keystoreProperty("keyAlias")
                keyPassword = keystoreProperty("keyPassword")
            }
        }
    }
    buildTypes {
        val configured = providers.gradleProperty("safebusApiUrl")
        fun literal(value: String) = "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""
        debug { buildConfigField("String", "API_BASE_URL", literal(configured.orElse("http://10.0.2.2:8080").get())) }
        release {
            buildConfigField("String", "API_BASE_URL", literal(configured.orElse("").get()))
            signingConfig = signingConfigs.findByName("release")
        }
    }
    // Keep both bundled languages available to the in-app language selector.
    bundle { language { enableSplit = false } }
}
dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.activity.compose)
    implementation(libs.core.ktx)
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.preview)
    debugImplementation(libs.compose.tooling)
    debugImplementation(libs.compose.test.manifest)
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.test)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.junit)
    testImplementation(libs.androidx.test.junit)
    constraints {
        androidTestImplementation("androidx.test.espresso:espresso-core:3.8.0-alpha03") {
            because("Android 17 removes the InputManager.getInstance API used by Espresso 3.7")
        }
    }
}

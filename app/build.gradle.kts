import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    // Seguridad: revisa si alguna librería tiene vulnerabilidades conocidas (CVE).
    // Se usa con: .\gradlew :app:dependencyCheckAnalyze  (no afecta la compilación normal)
    id("org.owasp.dependencycheck")
}

// Datos de firma para Google Play (ver keystore.properties.example). Nunca se suben a git.
val keystoreProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
val hasReleaseKey = keystoreProps.getProperty("storeFile") != null

// IDs de PRUEBA oficiales de Google AdMob
val testAdmobAppId = "ca-app-pub-3940256099942544~3347511713"
val testInterstitialId = "ca-app-pub-3940256099942544/1033173712"
val testBannerId = "ca-app-pub-3940256099942544/9214589741"
val testRewardedId = "ca-app-pub-3940256099942544/5224354917"
val testNativeId = "ca-app-pub-3940256099942544/2247696110"
val realAdmobAppId = providers.gradleProperty("ADMOB_APP_ID").getOrElse(testAdmobAppId)
val realInterstitialId = providers.gradleProperty("ADMOB_INTERSTITIAL_ID").getOrElse(testInterstitialId)
val realBannerId = providers.gradleProperty("ADMOB_BANNER_ID").getOrElse(testBannerId)
// Video con recompensa (herramientas Premium). Si falta en gradle.properties, en la versión de Play
// no se usa video: se muestra el anuncio de pantalla completa de siempre.
val realRewardedId = providers.gradleProperty("ADMOB_REWARDED_ID").getOrElse("")
// Anuncio nativo (tarjeta debajo de los resultados). Si falta en gradle.properties, en la versión
// de Play simplemente no se muestra.
val realNativeId = providers.gradleProperty("ADMOB_NATIVE_ID").getOrElse("")
val privacyUrl = providers.gradleProperty("PRIVACY_POLICY_URL").getOrElse("https://example.com/privacidad")
// Huella (PBKDF2) del código de revisión para Google Play. Vacío = la opción "¿Tienes un código?" no aparece.
// Se lee de secrets.properties (no se sube a GitHub).
val secretsProps = Properties().apply {
    val f = rootProject.file("secrets.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
val reviewCodeHash = secretsProps.getProperty("REVIEW_CODE_HASH")
    ?: providers.gradleProperty("REVIEW_CODE_HASH").getOrElse("")

android {
    namespace = "com.xyntra.wifiscanner"
    compileSdk = 36

    defaultConfig {
        // IMPORTANTE: el applicationId es el identificador único en Google Play y
        // NO se puede cambiar después de publicar.
        applicationId = "com.xyntra.wifiscanner"
        minSdk = 26
        targetSdk = 36
        versionCode = 5
        versionName = "1.3.1"

        manifestPlaceholders["admobAppId"] = testAdmobAppId
        buildConfigField("String", "INTERSTITIAL_AD_UNIT", "\"$testInterstitialId\"")
        buildConfigField("String", "BANNER_AD_UNIT", "\"$testBannerId\"")
        buildConfigField("String", "REWARDED_AD_UNIT", "\"$testRewardedId\"")
        buildConfigField("String", "NATIVE_AD_UNIT", "\"$testNativeId\"")
        buildConfigField("String", "PRIVACY_POLICY_URL", "\"$privacyUrl\"")
        buildConfigField("String", "REVIEW_CODE_HASH", "\"$reviewCodeHash\"")
    }

    signingConfigs {
        create("release") {
            if (hasReleaseKey) {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            manifestPlaceholders["admobAppId"] = realAdmobAppId
            buildConfigField("String", "INTERSTITIAL_AD_UNIT", "\"$realInterstitialId\"")
            buildConfigField("String", "BANNER_AD_UNIT", "\"$realBannerId\"")
            buildConfigField("String", "REWARDED_AD_UNIT", "\"$realRewardedId\"")
            buildConfigField("String", "NATIVE_AD_UNIT", "\"$realNativeId\"")
            if (hasReleaseKey) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.play.services.ads)
    implementation(libs.ump)
    implementation(libs.billing)
    implementation(libs.androidx.work.runtime.ktx)
    // Ventanita de calificación de Google Play dentro de la app
    implementation(libs.play.review)
    implementation(libs.okhttp)
    // Realidad aumentada para el mapa de calor (opcional: si el teléfono no la soporta, se usa el modo caminata)
    implementation(libs.arcore)
    // Generar el QR para compartir el WiFi (solo la parte "core", sin cámara)
    implementation(libs.zxing.core)
    // Versión nueva de Fragment: reemplaza la 1.1.0 vieja que traen otras librerías (aviso de Play Console)
    implementation("androidx.fragment:fragment-ktx:1.8.9")

    // Seguridad (OWASP Dependency-Check):
    // - Guava 31.1 (la trae Play Services) tiene CVE-2023-2976 y CVE-2020-8908; se fuerza una versión corregida.
    // - kotlin-stdlib-jdk7/jdk8 1.9.10 (viejas, las traen otras librerías): el BOM las alinea con Kotlin 2.2.10.
    implementation(platform("org.jetbrains.kotlin:kotlin-bom:2.2.10"))
    constraints {
        implementation("com.google.guava:guava:33.4.8-android") {
            because("CVE-2023-2976: Guava 31.1 crea archivos temporales que otras apps podrían leer")
        }
    }

    debugImplementation(libs.androidx.compose.ui.tooling)
    testImplementation(libs.junit)
}

// ============================================================
//  OWASP Dependency-Check (herramienta 3 de seguridad)
//  Ejecutar:  .\gradlew :app:dependencyCheckAnalyze
//  Reporte:   app\build\reports\dependency-check\dependency-check-report.html
// ============================================================
dependencyCheck {
    // Llave gratuita de la base de vulnerabilidades (NVD). Va en secrets.properties.
    nvd.apiKey = secretsProps.getProperty("NVD_API_KEY")?.trim() ?: ""
    // Solo las librerías que van DENTRO de la app de Google Play
    scanConfigurations = listOf("releaseRuntimeClasspath")
    // La NVD a veces está saturada (error 503): esperar más entre pedidos ayuda.
    nvd.delay = 6000
    formats = listOf("HTML", "JSON")
    // Analizadores que no aplican a una app Android (.NET, Node, etc.)
    analyzers.assemblyEnabled = false
    analyzers.nodeEnabled = false
    analyzers.nodeAuditEnabled = false
    analyzers.retirejs.enabled = false
    analyzers.ossIndex.enabled = false
    // Falsos positivos ya revisados (cada uno explica por qué)
    suppressionFile = rootProject.file("config/dependency-check-suppressions.xml").path
}

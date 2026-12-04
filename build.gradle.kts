// Archivo de compilación raíz. La configuración de la app está en app/build.gradle.kts
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    // OWASP Dependency-Check: se declara aquí (junto al plugin de Android) para que Gradle
    // use una sola versión de las librerías que comparten (commons-compress, commons-io).
    // Si no, el plugin de Android le "presta" una versión vieja y el análisis falla.
    id("org.owasp.dependencycheck") version "13.0.0" apply false
}

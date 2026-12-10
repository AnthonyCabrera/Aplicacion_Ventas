import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Entrada estándar para que Android Studio pueda importar el proyecto Gradle.
plugins {
    kotlin("jvm") version "2.3.21"
    id("com.android.application") version "9.0.1" apply false
    kotlin("plugin.compose") version "2.3.21" apply false
    id("com.google.devtools.ksp") version "2.3.12" apply false
    id("androidx.room") version "2.8.5" apply false
    id("com.google.dagger.hilt.android") version "2.59.2" apply false
    jacoco
}

// Estas opciones comparten el classpath del plugin Kotlin declarado arriba.
kotlin {
    jvmToolchain(25)
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

// Las dependencias, las pruebas, Java y el Wrapper se configuran en librerias.
apply(from = "librerias/gradle/build.gradle.kts")

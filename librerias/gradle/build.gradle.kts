import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.api.tasks.testing.Test
import org.gradle.api.tasks.wrapper.Wrapper

// Script aplicado desde el build.gradle.kts raíz, que declara los plugins.
// Los scripts aplicados usan tipos explícitos en lugar de accesores generados.
configure<JavaPluginExtension> {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

dependencies {
    add("implementation", kotlin("stdlib"))
    add("testImplementation", "junit:junit:4.13.2")
    // JUnit incluye Hamcrest como dependencia transitiva.
}

tasks.named<Test>("test") {
    useJUnit()
    testLogging {
        events("failed", "skipped")
    }
}

tasks.named<Wrapper>("wrapper") {
    gradleVersion = "9.3.0"
    distributionType = Wrapper.DistributionType.BIN
    jarFile = layout.projectDirectory.file("librerias/gradle/wrapper/gradle-wrapper.jar").asFile
}

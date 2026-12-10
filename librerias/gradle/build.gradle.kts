plugins {
    kotlin("jvm") version "2.3.21"
}

repositories {
    mavenCentral()
}

kotlin {
    jvmToolchain(25)
}

dependencies {
    implementation(kotlin("stdlib"))
    testImplementation("junit:junit:4.13.2")
    // JUnit incluye Hamcrest como dependencia transitiva.
}

tasks.test {
    useJUnit()
    testLogging {
        events("failed", "skipped")
    }
}

tasks.wrapper {
    gradleVersion = "9.3.0"
    distributionType = Wrapper.DistributionType.BIN
    jarFile = layout.projectDirectory.file("librerias/gradle/wrapper/gradle-wrapper.jar").asFile
}

import com.github.benmanes.gradle.versions.updates.DependencyUpdatesTask
import org.gradle.kotlin.dsl.withType

plugins {
    application
    id("com.github.ben-manes.versions") version "0.54.0"
    id("com.dorongold.task-tree") version "4.0.1"
    kotlin("jvm") version "2.3.21"
    id("com.gradleup.shadow") version "9.4.1"
}

repositories {
    mavenCentral()
}

dependencies {
//    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
}

kotlin {
    jvmToolchain(23)
}

application {
    mainClass.set("com.nurflugel.gravitydoodle.GravityDoodle")
    group = "com.nurflugel"
    version = "0.0.1-SNAPSHOT"
}

//jar {
//    manifest {
//        attributes 'Main-Class': 'com.yourcompany.YourMainClass' // Replace with your actual main class
//    }
//}


// Only use stable APIs - per https://github.com/ben-manes/gradle-versions-plugin
tasks.withType<DependencyUpdatesTask> {
    rejectVersionIf {
        isNonStable(candidate.version)
    }
}

fun isNonStable(version: String): Boolean {
    val stableKeyword = listOf("RELEASE", "FINAL", "GA").any { version.uppercase().contains(it) }
    val regex = "^[0-9,.v-]+(-r)?$".toRegex()
    val isStable = stableKeyword || regex.matches(version)
    return isStable.not()
}
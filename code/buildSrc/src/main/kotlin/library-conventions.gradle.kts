import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile
import org.springframework.boot.gradle.plugin.SpringBootPlugin

plugins {
    kotlin("jvm")
    id("java-library")
    id("io.gitlab.arturbosch.detekt")
    id("org.jlleitschuh.gradle.ktlint")
    id("io.spring.dependency-management")
}

dependencyManagement {
    imports {
        mavenBom(SpringBootPlugin.BOM_COORDINATES)
    }
}

// Spring's dependency-management plugin pins kotlin.version from the Spring Boot BOM
// across every configuration, including detekt's own tool classpath. That leaves detekt
// running against a Kotlin stdlib older than the one it was compiled with. Force detekt's
// configuration back to the project's own Kotlin version; this must be registered after the
// dependencyManagement block above so it wins the eachDependency override race.
val detektKotlinVersion = project.extensions.getByType<org.gradle.api.artifacts.VersionCatalogsExtension>()
    .named("libs")
    .findVersion("kotlin")
    .get()
    .requiredVersion

configurations.matching { it.name == "detekt" }.all {
    resolutionStrategy.eachDependency {
        if (requested.group == "org.jetbrains.kotlin") {
            useVersion(detektKotlinVersion)
        }
    }
}

// Java configuration
java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
    withJavadocJar()
    withSourcesJar()
}

// Kotlin compilation configuration
tasks.withType<KotlinCompile> {
    compilerOptions {
        freeCompilerArgs.add("-Xjsr305=strict")
        jvmTarget.set(JvmTarget.JVM_21)
    }
}

// Test configuration
tasks.withType<Test> {
    useJUnitPlatform()
    onlyIf {
        !project.hasProperty("skipTests")
    }

    filter {
        isFailOnNoMatchingTests = false
    }
}

detekt {
    buildUponDefaultConfig = true
    config.setFrom(files("${project.rootDir}/config/detekt/detekt.yml"))
}

ktlint {
    reporters {
        reporter(org.jlleitschuh.gradle.ktlint.reporter.ReporterType.PLAIN)
        reporter(org.jlleitschuh.gradle.ktlint.reporter.ReporterType.CHECKSTYLE)
    }
}

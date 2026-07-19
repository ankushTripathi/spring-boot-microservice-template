plugins {
    `kotlin-dsl`
}

repositories {
    gradlePluginPortal()
    mavenCentral()
}

dependencies {
  implementation(libs.kotlin.gradle.plugin)
  implementation(libs.spring.boot.gradle.plugin)
  implementation(libs.spring.dependency.plugin)
  implementation(libs.kotlin.spring.plugin)
  implementation(libs.kotlin.jpa.plugin)
  implementation(libs.kotlin.allopen.plugin)
  implementation(libs.detekt.gradle.plugin)
  implementation(libs.ktlint.gradle.plugin)
}

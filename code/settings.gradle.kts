rootProject.name = "setup"

include("microservice")
include("common-library")
include("common-test")

pluginManagement {
  plugins {
    `kotlin-dsl`
  }
  repositories {
    gradlePluginPortal()
    mavenCentral()
  }
}

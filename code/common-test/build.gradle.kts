plugins {
  id("library-conventions")
}

dependencies {
  // project dependencies
  api(project(":common-library"))

  // test-framework, exposed as `api` so one `testImplementation(project(":common-test"))` line
  // in a consumer brings everything transitively - that is this module's whole purpose.
  api(libs.junit.api)
  runtimeOnly(libs.junit.engine)
  runtimeOnly("org.junit.platform:junit-platform-launcher")
  api(libs.assertj.core)

  // spring test/web
  api("org.springframework.boot:spring-boot-starter-web")
  api(libs.spring.boot.test)
  api("com.fasterxml.jackson.module:jackson-module-kotlin")

  // testcontainers
  api(libs.spring.boot.testcontainers)
  api(libs.testcontainers.junit.jupiter)
  api(libs.testcontainers.postgresql)
  runtimeOnly(libs.postgresql)

  // JWT test-token minting
  api(libs.jjwt.api)
  runtimeOnly(libs.jjwt.impl)
  runtimeOnly(libs.jjwt.jackson)

  // downstream HTTP stub
  api(libs.okhttp.mockwebserver)

  testImplementation(libs.mockk)
}

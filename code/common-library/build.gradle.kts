plugins {
  id("library-conventions")
}

dependencies {
  compileOnly("org.springframework.boot:spring-boot-starter-web")
  compileOnly("org.springframework.boot:spring-boot-starter-validation")
  compileOnly("org.springframework.boot:spring-boot-starter-data-jpa")
  compileOnly(libs.springdoc.openapi.starter.webmvc.ui)

  implementation("org.jetbrains.kotlin:kotlin-reflect")
  implementation(libs.logstash.logback.encoder)
  implementation(libs.resilience4j.circuitbreaker)
  implementation(libs.resilience4j.bulkhead)
  implementation(libs.resilience4j.retry)
  implementation(libs.jjwt.api)

  runtimeOnly(libs.spring.boot.starter.actuator)
  runtimeOnly(libs.micrometer.tracing.bridge.otel)
  runtimeOnly(libs.jjwt.impl)
  runtimeOnly(libs.jjwt.jackson)

  testImplementation("org.springframework:spring-test")
  testImplementation("org.springframework.boot:spring-boot-starter-web")
  testImplementation("org.springframework.boot:spring-boot-starter-validation")
  testImplementation("org.springframework.boot:spring-boot-starter-data-jpa")
  testImplementation(libs.spring.boot.test)
  testImplementation(libs.assertj.core)
  testImplementation(libs.junit.api)
  testImplementation(libs.mockk)
  testImplementation(libs.resilience4j.circuitbreaker)
  testImplementation(libs.resilience4j.bulkhead)
  testImplementation(libs.resilience4j.retry)
  testImplementation("com.fasterxml.jackson.module:jackson-module-kotlin")
  testImplementation(libs.springdoc.openapi.starter.webmvc.ui)
  testImplementation(libs.okhttp.mockwebserver)
  testRuntimeOnly(libs.junit.engine)
  testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

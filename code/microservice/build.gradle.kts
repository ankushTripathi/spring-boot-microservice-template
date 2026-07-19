plugins {
  id("microservice-conventions")
}

springBoot {
  mainClass.set("io.github.ankushtripathi.setup.microservice.ApplicationKt")
}

dependencies {
  // project dependencies
  implementation(project(":common-library"))
  testImplementation(project(":common-test"))

// spring boot dependencies
  implementation("org.springframework.boot:spring-boot-starter-data-jpa")
  implementation("org.springframework.boot:spring-boot-starter-web")
  implementation("org.springframework.boot:spring-boot-starter-validation")
  implementation(libs.springdoc.openapi.starter.webmvc.ui)

  // kotlin plugins
  implementation("org.jetbrains.kotlin:kotlin-reflect")
  implementation("com.fasterxml.jackson.module:jackson-module-kotlin")

  // database
  implementation("org.flywaydb:flyway-core")
  implementation("org.flywaydb:flyway-database-postgresql")
  implementation(libs.hibernate.envers)
  runtimeOnly("org.postgresql:postgresql")
}

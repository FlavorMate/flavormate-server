import java.time.LocalDate
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
  alias(libs.plugins.kotlin.jvm)
  alias(libs.plugins.kotlin.all.open)
  alias(libs.plugins.quarkus)
  alias(libs.plugins.spotless)
}

repositories {
  mavenCentral()
  gradlePluginPortal()
  mavenLocal()
}

dependencies {
  implementation(enforcedPlatform(libs.quarkus.platform))
  implementation("io.quarkus:quarkus-config-yaml")
  implementation("io.quarkus:quarkus-container-image-jib")
  implementation("io.quarkus:quarkus-scheduler")
  implementation("io.quarkus:quarkus-hibernate-orm")
  implementation("io.quarkus:quarkus-hibernate-validator")
  implementation("io.quarkus:quarkus-jdbc-postgresql")
  implementation("io.quarkus:quarkus-smallrye-health")
  implementation("io.quarkus:quarkus-smallrye-jwt")
  implementation("io.quarkus:quarkus-smallrye-openapi")
  implementation("io.quarkus:quarkus-smallrye-jwt-build")
  implementation("io.quarkus:quarkus-kotlin")
  implementation("io.quarkus:quarkus-arc")
  implementation("io.quarkus:quarkus-rest")
  implementation("io.quarkus:quarkus-rest-qute")
  implementation("io.quarkus:quarkus-hibernate-orm-panache-kotlin")
  implementation("io.quarkus:quarkus-rest-jackson")
  implementation("io.quarkus:quarkus-elytron-security-common")
  implementation("io.quarkus:quarkus-flyway")
  implementation("io.quarkus:quarkus-oidc")
  implementation("io.quarkus:quarkus-info")
  implementation("io.quarkus:quarkus-qute")
  implementation("io.quarkus:quarkus-mailer")
  implementation("io.quarkus:quarkus-oidc-client")
  implementation("io.quarkus:quarkus-websockets-next")
  implementation(libs.kotlin.stdlib.jdk8)
  implementation(libs.apache.commons.io)
  implementation(libs.apache.commons.lang3)
  implementation(libs.apache.commons.compress)
  implementation(libs.jackson.datatype.jsr310)
  implementation(libs.jackson.module.kotlin)
  implementation(libs.nanoid)
  implementation(libs.ksoup.general)
  implementation(libs.ksoup.io)
  implementation(libs.apache.http.client5)
  implementation(libs.apache.tika.core)
  implementation(libs.apache.tika.langdetect)

  testImplementation("io.quarkus:quarkus-junit")
  testImplementation("io.quarkus:quarkus-junit-mockito")
  testImplementation("io.rest-assured:rest-assured")
  testImplementation(libs.assertj)
  testImplementation("io.quarkus:quarkus-jdbc-h2")
  testImplementation("io.quarkus:quarkus-test-security-jwt")
}

group = "de.flavormate"

version = "7.1.0"

java {
  sourceCompatibility = JavaVersion.VERSION_25
  targetCompatibility = JavaVersion.VERSION_25
}

tasks.withType<Test> {
  systemProperty("java.util.logging.manager", "org.jboss.logmanager.LogManager")

  // Quarkus loads .env from the working directory. Tests must not use the local configuration.
  val testWorkingDir = layout.buildDirectory.dir("test-working-dir").get().asFile
  workingDir = testWorkingDir
  doFirst { testWorkingDir.mkdirs() }
}

allOpen {
  annotation("jakarta.ws.rs.Path")
  annotation("jakarta.enterprise.context.ApplicationScoped")
  annotation("jakarta.persistence.Entity")
  annotation("io.quarkus.test.junit.QuarkusTest")
}

kotlin {
  compilerOptions {
    jvmTarget = JvmTarget.JVM_25
    javaParameters = true
  }
}

spotless {
  ratchetFrom("HEAD")
  format("misc") {
    // define the files to apply `misc` to
    target(".gitattributes", ".gitignore")

    // define the steps to apply to those files
    trimTrailingWhitespace()
    leadingSpacesToTabs()
    endWithNewline()
  }
  java {
    cleanthat()
    googleJavaFormat(
        libs.versions.google.java.format.get(),
      )
      .reflowLongStrings()
      .formatJavadoc(true)
      .reorderImports(true)
    formatAnnotations()
    removeUnusedImports()
    licenseHeader("/* Licensed under AGPLv3 2024 - ${LocalDate.now().year} */")
  }
  flexmark {
    target("**/*.md")
    // flexmark turns the content of Zensical admonitions and tabs into code blocks
    targetExclude("docs/**/*.md")
    flexmark()
  }
  format("styling") {
    target("**/*.css", "**/*.js", "**/*.json", "**/*.yaml")
    // Generated, see ApiDescriptionTest, and libraries
    targetExclude("docs/api/openapi.yaml", "src/main/resources/META-INF/resources/beercss-*/**")
    prettier()
  }
  kotlin {
    // by default the target is every '.kt' and '.kts' file in the java source sets
    ktlint()
    ktfmt().googleStyle()
    licenseHeader(
      "/* Licensed under AGPLv3 2024 - ${LocalDate.now().year} */",
    ) // or licenseHeaderFile
  }
  kotlinGradle {
    target("*.gradle.kts")
    ktlint()
    ktfmt().googleStyle()
  }
}

apply(from = "$projectDir/gradle/preCommit.gradle")

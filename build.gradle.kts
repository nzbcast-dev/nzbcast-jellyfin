plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.detekt)
    application
}

kotlin {
    jvmToolchain(17)
    compilerOptions { allWarningsAsErrors = true }
}

// Style and package rules, listed in detekt.yml; ./gradlew check runs them.
detekt {
    config.setFrom("detekt.yml")
}

// Named server, so it installs where the server always has: ~/nzbcast/server on the box, /opt/nzbcast/server with
// install.sh, both started as bin/server.
application {
    mainClass = "nzbcast.jellyfin.MainKt"
    applicationName = "server"
}

dependencies {
    implementation("nzbcast:server")
    implementation(libs.ktor.server.core)
    implementation(libs.ktor.server.websockets)
    implementation(libs.serialization.json)
    testImplementation(kotlin("test"))
    detektPlugins(project(":lint-rules"))
}

// Builds the app, then copies it to the box with deploy.sh: ./gradlew deploy -Phost=user@host
tasks.register<Exec>("deploy") {
    group = "distribution"
    description = "Builds the app and deploys it to the box with deploy.sh (-Phost=user@host)."
    dependsOn(tasks.installDist)
    environment("SKIP_BUILD", "1")
    commandLine(listOfNotNull("./deploy.sh", providers.gradleProperty("host").orNull))
}

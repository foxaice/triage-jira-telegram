plugins {
    kotlin("jvm") version "2.0.21"
    kotlin("plugin.serialization") version "2.0.21"
    application
    id("com.github.johnrengelman.shadow") version "8.1.1"
}

repositories {
    mavenCentral()
    maven { url = uri("https://jitpack.io") } // for kotlin-telegram-bot
}

application {
    mainClass.set("app.MainKt")
}

kotlin {
    jvmToolchain(17)
}

val ktorVersion = "3.1.2"
dependencies {
    implementation(kotlin("stdlib"))
    // Ktor client
    implementation("io.ktor:ktor-client-core:$ktorVersion")
    implementation("io.ktor:ktor-client-apache:$ktorVersion")
    implementation("io.ktor:ktor-client-content-negotiation:$ktorVersion")
    implementation("io.ktor:ktor-serialization-kotlinx-json:$ktorVersion")
    implementation("io.ktor:ktor-client-logging:$ktorVersion")

    // Logging
    implementation("org.slf4j:slf4j-simple:2.0.13")

    // Telegram Bot library (JitPack)
    implementation("io.github.kotlin-telegram-bot.kotlin-telegram-bot:telegram:6.3.0")

    // Google Gen AI (Gemini) SDK
    implementation("com.google.genai:google-genai:1.14.0")

    // CLI args
    implementation("org.jetbrains.kotlinx:kotlinx-cli:0.3.6")

    // Kotlinx serialization
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    
    // dotenv support
    implementation("io.github.cdimascio:dotenv-kotlin:6.4.1")
}

tasks.withType<Jar> {
    manifest {
        attributes["Main-Class"] = "app.MainKt"
    }
}

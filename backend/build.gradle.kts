plugins {
    kotlin("jvm") version "2.5.0"
    kotlin("plugin.serialization") version "2.5.0"
    id("io.ktor.plugin") version "3.6.2"
}

group = "mx.finanzasmart"
version = "1.0.0"

application {
    mainClass.set("mx.finanzasmart.AplicacionKt")
}

kotlin {
    jvmToolchain(21)
}

repositories {
    mavenCentral()
}

dependencies {
    // Servidor HTTP (Ktor)
    implementation("io.ktor:ktor-server-core")
    implementation("io.ktor:ktor-server-netty")
    implementation("io.ktor:ktor-server-content-negotiation")
    implementation("io.ktor:ktor-serialization-kotlinx-json")
    implementation("io.ktor:ktor-server-status-pages")
    implementation("io.ktor:ktor-server-auth")
    implementation("io.ktor:ktor-server-auth-jwt")
    implementation("io.ktor:ktor-server-cors")
    implementation("io.ktor:ktor-server-call-logging")
    implementation("io.ktor:ktor-server-rate-limit")
    implementation("io.ktor:ktor-server-forwarded-header")
    implementation("io.ktor:ktor-server-websockets")

    // Cliente HTTP para servicios de terceros (Gemini y Brevo)
    implementation("io.ktor:ktor-client-core")
    implementation("io.ktor:ktor-client-cio")
    implementation("io.ktor:ktor-client-content-negotiation")

    // Documentación OpenAPI + Swagger UI
    implementation("io.github.smiley4:ktor-openapi:5.7.0")
    implementation("io.github.smiley4:ktor-swagger-ui:5.7.0")
    implementation("io.github.smiley4:schema-kenerator-core:2.7.2")
    implementation("io.github.smiley4:schema-kenerator-serialization:2.7.2")
    implementation("io.github.smiley4:schema-kenerator-swagger:2.7.2")

    // Base de datos en la nube (PostgreSQL)
    implementation("org.postgresql:postgresql:42.7.15")
    implementation("com.zaxxer:HikariCP:7.1.0")

    // Seguridad: Argon2id para contraseñas y teléfono en formato E.164
    implementation("org.springframework.security:spring-security-crypto:7.2.0")
    implementation("org.bouncycastle:bcprov-jdk18on:1.87")
    implementation("com.googlecode.libphonenumber:libphonenumber:9.0.45")

    // Cola de mensajes (RabbitMQ) y base NoSQL (MongoDB) para la bitácora de actividad
    implementation("com.rabbitmq:amqp-client:5.25.0")
    implementation("org.mongodb:mongodb-driver-kotlin-coroutine:5.5.1")
    implementation("org.mongodb:bson-kotlinx:5.5.1")

    implementation("ch.qos.logback:logback-classic:1.6.8")

    testImplementation(kotlin("test"))
    testImplementation("io.ktor:ktor-server-test-host")
}

tasks.test {
    useJUnitPlatform()
}

ktor {
    fatJar {
        archiveFileName.set("finanzasmart-api.jar")
    }
}

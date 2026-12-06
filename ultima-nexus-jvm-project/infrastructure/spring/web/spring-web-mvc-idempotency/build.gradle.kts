plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Spring MVC - Runtime Idempotency-Key dedup (draft-ietf-httpapi-idempotency-key-header-08). " +
        "Ships a runtime-retained @Idempotent marker the framework's code generator stamps on every write " +
        "method whose entity carries @ApiMeta(idempotent = true), an IdempotencyStore SPI, and a " +
        "OncePerRequestFilter that replays the original response on retry and rejects key+body-hash " +
        "collisions with 422 Unprocessable Content (per the IETF draft)."

dependencies {
    api(projects.springWebBulk)
    api(libs.jakarta.servlet.api)
    api(libs.spring.web)
    api(libs.spring.webmvc)
    compileOnly(libs.spring.data.redis)
    compileOnly(libs.spring.jdbc)
    compileOnly(libs.spring.tx)
    runtimeOnly(libs.spring.core)

    testImplementation(libs.assertj.core)
    testImplementation(libs.h2)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
    testImplementation(libs.spring.data.redis)
    testImplementation(libs.spring.jdbc)
    testImplementation(libs.spring.test)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.logback.classic)
}

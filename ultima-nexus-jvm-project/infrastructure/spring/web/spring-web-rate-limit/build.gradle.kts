plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Spring Web - Stack-neutral token-bucket rate limiting (Bucket4j) shared by the Spring MVC " +
        "and Spring WebFlux enforcement modules: the runtime-retained @RateLimited marker the framework's code " +
        "generator stamps on every controller whose entity carries @RateLimit, the rate-limit policy, window and " +
        "throttle model, the BucketProvider SPI, the route limits matched by path, the RFC 9457 problem body, the " +
        "IETF RateLimit-* verdict, and the trusted-proxy rule both web stacks use to decide a caller's address. " +
        "Free of servlet and reactive types, so depending on it never selects a web stack."

dependencies {
    api(libs.bucket4j.core)
    implementation(libs.spring.web)

    testImplementation(libs.assertj.core)
    testImplementation(libs.junit.jupiter.api)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.logback.classic)
}

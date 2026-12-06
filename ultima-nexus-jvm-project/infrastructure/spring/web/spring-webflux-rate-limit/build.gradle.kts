plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Spring WebFlux - Wire-level token-bucket rate limiting (Bucket4j), the reactive peer of " +
        "the Spring MVC module. Enforces the same @RateLimited marker through a WebFilter instead of a " +
        "HandlerInterceptor, which WebFlux never invokes, rejecting exhausted clients with 429 Too Many " +
        "Requests + Retry-After + IETF RateLimit-* headers + an RFC 9457 problem body, plus a WebFilter limiting " +
        "routes by path ahead of Spring Security. Reuses the policy, window, bucket-provider, route and " +
        "trusted-proxy types of the stack-neutral rate-limit module; only the request-facing seams differ, and " +
        "no servlet type reaches the classpath."

dependencies {
    api(projects.springWebRateLimit)
    api(libs.reactor.core)
    api(libs.spring.core)
    api(libs.spring.web)
    api(libs.spring.webflux)
    implementation(libs.bucket4j.core)
    implementation(libs.reactive.streams)

    testImplementation(libs.assertj.core)
    testImplementation(libs.junit.jupiter.api)
    testImplementation(libs.spring.test)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.logback.classic)
    testRuntimeOnly(libs.spring.context)
}

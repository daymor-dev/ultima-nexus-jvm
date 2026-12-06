plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Spring MVC - Wire-level token-bucket rate limiting (Bucket4j) on the servlet stack. A " +
        "HandlerInterceptor reads the stack-neutral @RateLimited marker, consumes one token per request and " +
        "rejects exhausted clients with 429 Too Many Requests + Retry-After + IETF RateLimit-* headers + an RFC " +
        "9457 problem body; ships the servlet RateLimitKeyResolver SPI and its default (USER / API_KEY / IP / " +
        "TENANT), and a servlet filter limiting routes by path ahead of Spring Security (for filter-served routes " +
        "no handler interceptor reaches). The policy, bucket-provider, route and trusted-proxy types it enforces " +
        "come from the stack-neutral rate-limit module."

dependencies {
    api(projects.springWebRateLimit)
    api(libs.jakarta.servlet.api)
    api(libs.spring.web)
    api(libs.spring.webmvc)
    implementation(libs.bucket4j.core)

    testImplementation(libs.assertj.core)
    testImplementation(libs.junit.jupiter.api)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
    testImplementation(libs.spring.test)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.logback.classic)
}

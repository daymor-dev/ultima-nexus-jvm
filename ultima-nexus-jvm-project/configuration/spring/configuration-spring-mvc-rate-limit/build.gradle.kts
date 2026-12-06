plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Auto-Configuration - Registers rate-limit enforcement on the servlet stack: the " +
        "@RateLimited-aware RateLimitInterceptor, the default USER / API_KEY / IP / TENANT key resolver, the RFC " +
        "9457 problem-body writer, and a filter ahead of Spring Security enforcing the route limits. Active only " +
        "in a servlet web application; the bucket backend, trusted-proxy rule, route limits and throttle cap come " +
        "from the stack-neutral rate-limit auto-configuration it orders after."

dependencies {
    api(projects.configurationSpringRateLimit)
    api(projects.springWebMvcRateLimit)
    api(projects.springWebRateLimit)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.context)
    api(libs.spring.webmvc)
    implementation(libs.jakarta.servlet.api)
    implementation(libs.spring.boot)

    testImplementation(libs.assertj.core)
    testImplementation(libs.spring.boot.test)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.logback.classic)
}

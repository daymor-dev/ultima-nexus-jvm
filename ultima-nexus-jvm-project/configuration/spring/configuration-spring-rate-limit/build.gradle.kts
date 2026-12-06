plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.configuration.processor)
}

description =
    "Ultima Nexus JVM Auto-Configuration - Stack-neutral token-bucket rate limiting shared by the Spring MVC and " +
        "Spring WebFlux auto-configurations: binds ultima-nexus.rate-limit.*, registers the BucketProvider backend " +
        "selected by ultima-nexus.rate-limit.backend (an in-memory Caffeine cache by default, or a shared Redis " +
        "store over Bucket4j's Lettuce compare-and-swap proxy manager), the trusted-proxy rule for caller " +
        "addresses, the route limits declared under ultima-nexus.rate-limit.routes or contributed as RouteRateLimit " +
        "beans, and the throttle cap. Brings no servlet or reactive type onto the classpath."

dependencies {
    api(projects.springWebRateLimit)
    api(libs.bucket4j.core)
    api(libs.spring.beans)
    api(libs.spring.boot)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.context)
    api(libs.spring.core)
    implementation(libs.bucket4j.caffeine)
    implementation(libs.caffeine)
    compileOnly(libs.bucket4j.lettuce)
    compileOnly(libs.lettuce.core)
    compileOnly(libs.spring.boot.data.redis)

    testImplementation(libs.assertj.core)
    testImplementation(libs.spring.boot.test)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.logback.classic)
}

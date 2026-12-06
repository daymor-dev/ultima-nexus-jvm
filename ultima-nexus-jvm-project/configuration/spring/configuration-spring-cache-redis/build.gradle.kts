plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Auto-Configuration - Redis-specific cache auto-config: reads the framework's CacheProperties " +
        "and registers a RedisCacheCustomizer bean that applies per-region TTL policy to the RedisCacheManager Spring " +
        "Boot auto-detects on a Spring Data Redis classpath. Lettuce-only per Spring's 2026 recommendation."

dependencies {
    api(projects.applicationContractCache)
    api(projects.configurationSpringCache)
    api(projects.springCacheRedis)
    "integrationTestImplementation"(libs.assertj.core)
    "integrationTestImplementation"(libs.awaitility)
    "integrationTestImplementation"(libs.spring.beans)
    "integrationTestImplementation"(libs.spring.boot.autoconfigure)
    "integrationTestImplementation"(libs.spring.boot.test)
    "integrationTestImplementation"(libs.spring.context)
    "integrationTestImplementation"(libs.spring.context.support)
    "integrationTestImplementation"(libs.spring.data.redis)
    "integrationTestImplementation"(libs.spring.test)
    "integrationTestImplementation"(libs.testcontainers)
    "integrationTestRuntimeOnly"(libs.spring.boot)
    "integrationTestRuntimeOnly"(libs.spring.boot.cache)
    "integrationTestRuntimeOnly"(libs.spring.boot.starter.cache)
    "integrationTestRuntimeOnly"(libs.spring.boot.starter.data.redis)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.boot.cache)
    api(libs.spring.context)
    api(libs.spring.core)
    compileOnly(libs.spring.data.redis)
    runtimeOnly(libs.spring.boot)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.spring.beans)
    testImplementation(libs.spring.boot)
    testImplementation(libs.spring.boot.test)
    testRuntimeOnly(libs.spring.data.redis)
}

plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Auto-Configuration - Caffeine-specific cache auto-config: reads the framework's CacheProperties " +
        "and registers a CaffeineCacheCustomizer bean that applies per-region TTL / maximum-size policy to the " +
        "CaffeineCacheManager Spring Boot auto-detects on a Caffeine classpath."

dependencies {
    api(projects.applicationContractCache)
    api(projects.configurationSpringCache)
    api(projects.springCacheCaffeine)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.boot.cache)
    api(libs.spring.context)
    api(libs.spring.context.support)
    compileOnly(libs.caffeine)
    runtimeOnly(libs.spring.boot)

    testImplementation(libs.assertj.core)
    testImplementation(libs.spring.beans)
    testImplementation(libs.spring.boot)
    testImplementation(libs.spring.boot.test)
    testCompileOnly(libs.caffeine)
    testRuntimeOnly(libs.caffeine)
}

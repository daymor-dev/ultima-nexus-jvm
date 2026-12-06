plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - Caffeine adapter for the Spring Cache bridge: the CacheManagerCustomizer that " +
        "applies per-region TTL / maximum-size builders to a CaffeineCacheManager, plus the immutable CaffeineRegionSpec " +
        "carrier the auto-config module binds the framework's CacheProperties into."

dependencies {
    api(projects.applicationContractCache)
    api(libs.spring.boot.cache)
    api(libs.spring.context)
    api(libs.spring.context.support)
    implementation(libs.caffeine)

    testImplementation(libs.assertj.core)
}

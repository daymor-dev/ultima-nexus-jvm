plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - Redis adapter for the Spring Cache bridge: the RedisCacheManagerBuilderCustomizer " +
        "that applies per-region TTL policy to a RedisCacheManager via RedisCacheConfiguration, plus the immutable " +
        "RedisRegionSpec carrier the auto-config module binds the framework's CacheProperties into. Lettuce-driver only " +
        "per Spring's 2026 recommendation; Jedis is not supported."

dependencies {
    api(projects.applicationContractCache)
    api(libs.spring.boot.cache)
    api(libs.spring.context)
    api(libs.spring.data.redis)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
}

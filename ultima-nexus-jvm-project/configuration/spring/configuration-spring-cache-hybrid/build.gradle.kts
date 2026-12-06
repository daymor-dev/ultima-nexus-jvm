plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.configuration.processor)
}

description =
    "Ultima Nexus JVM Auto-Configuration - Hybrid two-tier cache auto-config: composes the Caffeine adapter and the " +
        "Redis adapter into a single TwoTierCacheManager (Caffeine near + Redis far + Redis pub/sub cross-node " +
        "invalidation). Gated on both Caffeine and Spring Data Redis on the classpath; opt-in via " +
        "ultima-nexus.cache.hybrid.enabled=true."

dependencies {
    api(projects.applicationContractCache)
    api(projects.configurationSpringCache)
    api(projects.configurationSpringCacheCaffeine)
    api(projects.configurationSpringCacheRedis)
    api(projects.springCacheHybrid)
    "integrationTestCompileOnly"(libs.caffeine)
    "integrationTestCompileOnly"(libs.lettuce.core)
    "integrationTestImplementation"(libs.assertj.core)
    "integrationTestImplementation"(libs.spring.context)
    "integrationTestImplementation"(libs.spring.context.support)
    "integrationTestImplementation"(libs.spring.data.redis)
    "integrationTestImplementation"(libs.testcontainers)
    "integrationTestRuntimeOnly"(libs.caffeine)
    "integrationTestRuntimeOnly"(libs.lettuce.core)
    api(libs.spring.boot)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.context)
    api(libs.spring.context.support)
    api(libs.spring.core)
    api(libs.spring.data.redis)
    implementation(projects.springCacheCaffeine)
    implementation(projects.springCacheRedis)
    compileOnly(libs.caffeine)
    compileOnly(libs.micrometer.core)
    compileOnly(libs.spotbugs.annotations)
    runtimeOnly(libs.caffeine)

    testImplementation(libs.assertj.core)
    testImplementation(libs.micrometer.core)
    testImplementation(libs.spring.beans)
    testImplementation(libs.spring.boot.test)
    testRuntimeOnly(libs.spring.data.redis)
}

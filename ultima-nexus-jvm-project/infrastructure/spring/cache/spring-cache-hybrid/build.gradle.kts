plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - Hybrid two-tier cache bridge composing Caffeine (near) + Redis (far) into a " +
        "single TwoTierCacheManager. Reads consult near first then far; writes invalidate near then write far and " +
        "publish to a Redis pub/sub channel so every other JVM evicts its local near copy. Solves the cross-node " +
        "consistency vs. microsecond-read tradeoff that single-tier Caffeine and single-tier Redis each force."

dependencies {
    api(projects.applicationContractCache)
    api(libs.spring.context)
    api(libs.spring.context.support)
    api(libs.spring.data.redis)
    compileOnly(libs.caffeine)
    compileOnly(libs.spotbugs.annotations)
    runtimeOnly(libs.caffeine)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
    testCompileOnly(libs.caffeine)
}

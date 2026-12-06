plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.starter)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.library)
}

description =
    "Ultima Nexus JVM Starter - Cache family: aggregates every cache backend leaf (Caffeine, Redis, and the " +
        "hybrid two-tier) so a consumer adopts the whole caching capability with one dependency and selects the " +
        "active backend via spring.cache.type / ultima-nexus.cache.* at runtime."

dependencies {
    api(projects.starterSpringCacheCaffeine)
    api(projects.starterSpringCacheRedis)
    api(projects.starterSpringCacheHybrid)
}

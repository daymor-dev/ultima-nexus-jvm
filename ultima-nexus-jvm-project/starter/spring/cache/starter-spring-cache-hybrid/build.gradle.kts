plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.starter)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.library)
}

description =
    "Ultima Nexus JVM Starter - Pre-wires the framework's hybrid two-tier cache (Caffeine near + Redis far + Redis " +
        "pub/sub cross-node invalidation). Pulls in the Caffeine + Redis adapters, the hybrid TwoTierCacheManager, all " +
        "three cache auto-configs (vendor-neutral + Caffeine + Redis + hybrid), Spring Cache, Spring Data Redis " +
        "(Lettuce). Application sets ultima-nexus.cache.hybrid.enabled=true to opt in; the hybrid becomes the @Primary " +
        "CacheManager."

dependencies {
    api(projects.configurationSpringCache)
    api(projects.configurationSpringCacheCaffeine)
    api(projects.configurationSpringCacheRedis)
    api(projects.configurationSpringCacheHybrid)
    api(projects.springCache)
    api(projects.springCacheCaffeine)
    api(projects.springCacheRedis)
    api(projects.springCacheHybrid)
    api(projects.starterSpringBase)
    api(libs.spring.boot.starter.cache)
    api(libs.spring.boot.starter.data.redis)
    api(libs.caffeine)
}

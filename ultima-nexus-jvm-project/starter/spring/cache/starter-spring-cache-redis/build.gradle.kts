plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.starter)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.library)
}

description =
    "Ultima Nexus JVM Starter - Pre-wires the framework's cache layer over Redis: pulls in the Spring Cache " +
        "abstraction, Spring Data Redis (Lettuce driver), the framework's vendor-neutral Spring Cache bridge, and " +
        "both cache auto-configs (vendor-neutral + Redis-specific). Application sets spring.cache.type=redis (or omits " +
        "it — auto-detected) and uses @Cached on entities; per-region TTL honoured via ultima-nexus.cache.* properties."

dependencies {
    api(projects.configurationSpringCache)
    api(projects.configurationSpringCacheRedis)
    api(projects.springCache)
    api(projects.springCacheRedis)
    api(projects.starterSpringBase)
    api(libs.spring.boot.starter.cache)
    api(libs.spring.boot.starter.data.redis)
}

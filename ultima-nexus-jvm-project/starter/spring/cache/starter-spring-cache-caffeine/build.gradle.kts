plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.starter)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.library)
}

description =
    "Ultima Nexus JVM Starter - Pre-wires the framework's cache layer over Caffeine: pulls in the Spring Cache " +
        "abstraction, the Caffeine provider, the framework's vendor-neutral Spring Cache bridge, and both cache " +
        "auto-configs (vendor-neutral + Caffeine-specific). Application sets spring.cache.type=caffeine (or omits it — " +
        "auto-detected) and uses @Cached on entities; per-region TTL / max-size honoured via ultima-nexus.cache.* properties."

dependencies {
    api(projects.configurationSpringCache)
    api(projects.configurationSpringCacheCaffeine)
    api(projects.springCache)
    api(projects.springCacheCaffeine)
    api(projects.starterSpringBase)
    api(libs.spring.boot.starter.cache)
    api(libs.caffeine)
}

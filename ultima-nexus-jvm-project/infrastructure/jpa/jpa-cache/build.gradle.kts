plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.starter)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.library)
}

description =
    "Ultima Nexus JVM Infrastructure - Zero-source aggregator for the JPA L2 cache: pulls in the " +
        "hibernate-jcache region-factory adapter and a JCache provider (Caffeine). An application drops this dependency " +
        "and configures hibernate.cache.use_second_level_cache=true plus hibernate.cache.region.factory_class=jcache to " +
        "activate the L2 cache annotations the framework generates on @Cached entities (@Cache(usage, region), " +
        "@NaturalIdCache(region), and per-collection @Cache emissions on @OneToMany / @ManyToMany fields)."

dependencies {
    api(libs.hibernate.jcache)
    api(libs.caffeine.jcache)
}

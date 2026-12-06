plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    api(projects.domainIdentifiable)

    testImplementation(libs.assertj.core)
}

description =
    "Ultima Nexus JVM Application - Cache contracts: EntityCache<I, M> SPI, CacheKeyGenerator<I> SPI, CacheRegion + CacheStatistics records for the vendor-neutral application-cache port."

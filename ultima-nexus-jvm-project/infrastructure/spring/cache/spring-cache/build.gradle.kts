plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - Spring Cache bridge implementing the vendor-neutral EntityCache SPI on top of " +
        "Spring's Cache / CacheManager abstraction; provides the default CacheKeyGenerator, CacheRegionResolver, and " +
        "ImmutableCachePolicy used by the framework's cache codegen weave."

dependencies {
    api(projects.applicationContractCache)
    api(projects.domainIdentifiable)
    api(libs.spring.context)

    testImplementation(libs.assertj.core)
}

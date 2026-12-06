plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.configuration.processor)
}

description =
    "Ultima Nexus JVM Auto-Configuration - Vendor-neutral cache auto-config: wires the framework's CacheKeyGenerator " +
        "and CacheRegionResolver beans, exposes the ultima-nexus.cache.* CacheProperties record, and back-offs when the " +
        "user supplies their own implementations."

dependencies {
    api(projects.applicationContractCache)
    api(projects.springCache)
    api(libs.spring.beans)
    api(libs.spring.boot)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.context)
    api(libs.spring.core)
    implementation(libs.spring.context.support)
    compileOnly(libs.spring.boot.actuator.autoconfigure)
    runtimeOnly(libs.spring.tx)

    testImplementation(libs.assertj.core)
    testImplementation(libs.spring.boot.test)
    testImplementation(libs.spring.test)
    testCompileOnly(libs.spring.boot.actuator.autoconfigure)
}

plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.configuration.processor)
}

description =
    "Ultima Nexus JVM Auto-Configuration - Feature-flag auto-config: exposes the ultima-nexus.feature-flags.* " +
        "properties an operator retunes per environment, wires the configuration-backed provider as the " +
        "zero-infrastructure default, steps aside for a managed backend when one is present, and adds the " +
        "reactive peer plus the tenant-aware evaluation subject."

dependencies {
    api(projects.applicationContractFeatureflag)
    api(projects.applicationContractTenancy)
    api(projects.featureflagCore)
    api(projects.featureflagStore)
    api(libs.spring.beans)
    api(libs.spring.boot)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.boot.sql)
    api(libs.spring.context)
    api(libs.spring.core)
    implementation(projects.r2dbcStartup)
    implementation(libs.reactive.streams)
    compileOnly(projects.applicationContractUi)
    compileOnly(projects.springWebMvcFeatureFlag)
    compileOnly(projects.springWebfluxFeatureFlag)
    compileOnly(libs.reactor.core)
    compileOnly(libs.spring.jdbc)
    compileOnly(libs.spring.r2dbc)
    compileOnly(libs.spring.security.core)
    compileOnly(libs.spring.webflux)
    compileOnly(libs.spring.webmvc)

    testImplementation(projects.applicationContractUi)
    testImplementation(projects.springWebMvcFeatureFlag)
    testImplementation(projects.springWebfluxFeatureFlag)
    testImplementation(libs.assertj.core)
    testImplementation(libs.reactor.test)
    testImplementation(libs.spring.boot.test)
    testImplementation(libs.spring.boot.webflux)
    testImplementation(libs.spring.r2dbc)
    testImplementation(libs.spring.security.core)
    testImplementation(libs.spring.web)
    testRuntimeOnly(libs.reactor.core)
    testRuntimeOnly(libs.spring.jdbc)
    testRuntimeOnly(libs.spring.webmvc)
}

plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    api(projects.applicationContractChangefeed)
    api(projects.applicationContractSecurity)
    api(projects.applicationContractTenancy)
    api(libs.reactor.core)
    api(libs.spring.web)
    implementation(projects.applicationContractEvent)
    implementation(projects.reactorFlow)

    testImplementation(libs.assertj.core)
    testImplementation(libs.reactive.streams)
    testImplementation(libs.reactor.test)
    testRuntimeOnly(libs.junit.jupiter.engine)
}

description =
    "Ultima Nexus JVM Infrastructure - Change-feed web transport: the MvcControllerStream base that serves an entity's " +
        "live change feed as a Server-Sent Events endpoint, subscribing to the neutral ChangeFeedPort and streaming " +
        "each ChangeEvent as it commits, scoped to the caller's tenant."

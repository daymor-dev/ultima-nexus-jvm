plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    api(projects.applicationContractChangefeed)
    api(projects.applicationContractEvent)
    api(projects.applicationContractSecurity)
    api(projects.applicationContractTenancy)
    api(projects.applicationContractUi)
    api(libs.spring.tx)
    implementation(projects.domainIdentifiable)
    implementation(projects.reactorFlow)
    implementation(libs.reactive.streams)
    implementation(libs.reactor.core)
    compileOnly(libs.spotbugs.annotations)
    runtimeOnly(libs.micrometer.observation)

    testImplementation(libs.assertj.core)
    testImplementation(libs.reactor.test)
    testRuntimeOnly(libs.junit.jupiter.engine)
}

description =
    "Ultima Nexus JVM Infrastructure - Change-feed backend: the SinkChangeFeed broadcaster fulfilling both " +
        "ChangeFeedPort and ChangeFeedPublisher over a Reactor multicast sink, and the EntityEventChangeFeedBridge " +
        "that turns each committed EntityEvent into a neutral ChangeEvent and fans it out to live subscribers."

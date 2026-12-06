plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.configuration.processor)
}

description =
    "Ultima Nexus JVM Auto-Configuration - Registers the default RestClient-backed ClientTransport for a generated " +
        "typed client and binds the ultima-nexus.client.* per-service base URLs, so a monorepo application wires the " +
        "client with no code while an alternative transport takes over by declaring its own ClientTransport bean."

dependencies {
    api(projects.applicationContractClient)
    api(projects.clientTransportJdk)
    api(libs.jackson3.databind)
    api(libs.spring.beans)
    api(libs.spring.boot)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.boot.http.client)
    api(libs.spring.boot.restclient)
    api(libs.spring.context)
    api(libs.spring.core)
    api(libs.spring.web)
    implementation(projects.clientTransportRest)
    implementation(projects.httpClientRequestFactory)
    implementation(libs.jackson3.core)

    testImplementation(libs.assertj.core)
    testImplementation(libs.spring.boot.test)
    testRuntimeOnly(libs.junit.jupiter.engine)
}

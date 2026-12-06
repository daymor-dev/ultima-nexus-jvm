plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.configuration.processor)
}

description =
    "Ultima Nexus JVM Auto-Configuration - Registers the outbound HTTP-client runtime from ultima-nexus.http.*: the " +
        "default RestClient-backed HttpClientPort and WebClient-backed ReactiveHttpClientPort with per-service base " +
        "URL and timeouts, conditional on the absence of an application-supplied client so a different HTTP backend " +
        "can take over."

dependencies {
    api(projects.applicationContractDiscovery)
    api(projects.applicationContractHttp)
    api(libs.spring.beans)
    api(libs.spring.boot)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.boot.http.client)
    api(libs.spring.boot.restclient)
    api(libs.spring.context)
    api(libs.spring.core)
    api(libs.spring.web)
    implementation(projects.httpClientRequestFactory)
    implementation(projects.httpClientRest)
    implementation(libs.spring.tx)
    compileOnly(projects.httpClientWebclient)
    compileOnly(libs.spring.boot.webclient)
    compileOnly(libs.spring.webflux)

    testImplementation(projects.httpClientWebclient)
    testImplementation(libs.assertj.core)
    testImplementation(libs.reactor.core)
    testImplementation(libs.spring.boot.test)
    testImplementation(libs.spring.boot.webclient)
    testImplementation(libs.spring.test)
    testImplementation(libs.spring.webflux)
    testRuntimeOnly(libs.junit.jupiter.engine)
}

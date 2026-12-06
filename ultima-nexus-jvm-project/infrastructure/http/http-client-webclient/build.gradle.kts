plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - WebClient reactive HTTP-client backend: the WebClientHttpClient that fulfils " +
        "the vendor-neutral ReactiveHttpClientPort by resolving a logical service to its base URL and issuing the " +
        "request through Spring's reactive WebClient, bridging the Reactor Mono back to a java.util.concurrent.Flow " +
        "publisher so no Reactor type leaks into the application's reactive ports, plus the scheme-routing connector " +
        "that keeps the JDK connector off the deprecated cleartext h2c upgrade, and the WebClient builders that apply " +
        "every WebClientCustomizer last so the application's own wins, from the setup resolved once out of what " +
        "Spring Boot registered."

dependencies {
    api(projects.applicationContractDiscovery)
    api(projects.applicationContractHttp)
    api(libs.reactor.core)
    api(libs.spring.beans)
    api(libs.spring.boot.http.client)
    api(libs.spring.boot.webclient)
    api(libs.spring.web)
    api(libs.spring.webflux)
    implementation(projects.reactorFlow)
    implementation(libs.reactive.streams)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
    testImplementation(libs.reactor.test)
    testImplementation(libs.spring.core)
    testRuntimeOnly(libs.junit.jupiter.engine)
}

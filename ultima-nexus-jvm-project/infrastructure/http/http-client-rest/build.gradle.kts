plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - RestClient HTTP-client backend: the RestClientHttpClient that fulfils the " +
        "vendor-neutral HttpClientPort by resolving a logical service to its base URL and issuing the request through " +
        "Spring's RestClient, translating the response and any failure back into the neutral contract."

dependencies {
    api(projects.applicationContractDiscovery)
    api(projects.applicationContractHttp)
    api(libs.spring.web)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
    testRuntimeOnly(libs.junit.jupiter.engine)
}

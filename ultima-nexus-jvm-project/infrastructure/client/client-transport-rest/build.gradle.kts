plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - RestClient typed-client transport: the RestClientTransport that fulfils the " +
        "vendor-neutral ClientTransport for a generated typed client used inside a Spring application, resolving a " +
        "logical service to its base URL, binding path variables and query parameters, and decoding an RFC 9457 " +
        "problem document from a failed response into the neutral ClientException."

dependencies {
    api(projects.applicationContractClient)
    api(libs.spring.web)
    implementation(libs.spring.core)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
    testRuntimeOnly(libs.junit.jupiter.engine)
}

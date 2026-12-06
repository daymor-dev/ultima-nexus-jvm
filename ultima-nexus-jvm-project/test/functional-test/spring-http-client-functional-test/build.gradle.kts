plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Test - Outbound HTTP functional test support " +
        "(a recording HttpClientPort stub so a @CallHttp write path runs with no downstream service, and a real " +
        "WireMock downstream a @CallHttpReactive write path is proven against)."

dependencies {
    api(projects.applicationContractDiscovery)
    api(projects.applicationContractHttp)
    api(projects.springFunctionalTest)
    api(libs.junit.jupiter.api)
    api(libs.spring.boot.test)
    api(libs.spring.context)
    implementation(libs.assertj.core)
    implementation(libs.json.path)
    implementation(libs.spring.web)
    implementation(libs.testcontainers)
    compileOnly(libs.jspecify)
}

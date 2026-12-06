plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.report)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description = "Ultima Nexus JVM Serializer - Jackson ObjectMapper serialization and customization support."

dependencies {
    api(projects.adapterSerializer)
    api(projects.annotationJvm)
    api(projects.applicationContractPagination)
    api(projects.applicationContractSecurity)
    api(libs.jackson3.core)
    api(libs.jackson3.databind)
    implementation(projects.applicationContractClient)
    implementation(projects.applicationException)
    compileOnly(libs.spring.data.jdbc)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
    testImplementation(libs.spring.data.jdbc)
}

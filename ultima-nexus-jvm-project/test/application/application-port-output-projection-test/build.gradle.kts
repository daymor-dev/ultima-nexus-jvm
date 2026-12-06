plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description = "Ultima Nexus JVM Test - Vendor-neutral test contracts for projection output ports."

dependencies {
    api(projects.applicationContractFilter)
    api(projects.applicationContractProjection)
    api(projects.applicationPortOutputProjection)
    api(libs.junit.jupiter.api)
    implementation(projects.applicationContractPagination)
    implementation(projects.domainIdentifiable)
    implementation(libs.assertj.core)
}

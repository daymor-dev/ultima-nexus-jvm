plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description = "Ultima Nexus JVM Test - Vendor-neutral test contracts for paginated output ports."

dependencies {
    api(projects.applicationPortOutputPagination)
    api(libs.junit.jupiter.api)
    implementation(projects.applicationContractPagination)
    implementation(projects.domainIdentifiable)
    implementation(libs.assertj.core)
}

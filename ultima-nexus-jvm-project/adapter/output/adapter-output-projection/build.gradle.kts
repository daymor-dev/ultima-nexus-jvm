plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

dependencies {
    api(projects.applicationContractPagination)
    api(projects.applicationPortOutputProjection)
    implementation(projects.applicationContractProjection)
    implementation(projects.domainIdentifiable)
}

description = "Ultima Nexus JVM Adapter - Output adapter interfaces for projected read-side response transformation."

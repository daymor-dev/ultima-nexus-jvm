plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    api(projects.adapter)
    api(projects.applicationContractPagination)
    api(projects.applicationPortOutputPagination)
    implementation(projects.domainIdentifiable)
}

description = "Ultima Nexus JVM Adapter - Output adapter interfaces for paginated read-side response transformation."

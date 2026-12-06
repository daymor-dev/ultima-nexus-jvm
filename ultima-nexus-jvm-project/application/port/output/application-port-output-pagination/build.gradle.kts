plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

dependencies {
    api(projects.applicationContractPagination)
    implementation(projects.domainIdentifiable)
}

description = "Ultima Nexus JVM Application - Output port interfaces for paginated read-side persistence operations."

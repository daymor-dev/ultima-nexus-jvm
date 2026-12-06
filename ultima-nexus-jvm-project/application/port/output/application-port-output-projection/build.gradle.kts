plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

dependencies {
    api(projects.applicationContractFilter)
    api(projects.applicationContractPagination)
    api(projects.applicationContractSecurity)
    implementation(projects.applicationContractProjection)
    implementation(projects.domainIdentifiable)
}

description = "Ultima Nexus JVM Application - Output port interfaces for projected read-side persistence operations."

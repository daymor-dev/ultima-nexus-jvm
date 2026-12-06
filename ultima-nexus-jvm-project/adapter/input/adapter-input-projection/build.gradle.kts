plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

dependencies {
    api(projects.adapter)
    api(projects.applicationContractFilter)
    api(projects.applicationContractPagination)
    api(projects.applicationContractProjection)
    api(projects.applicationPortInputProjection)
    implementation(projects.domainIdentifiable)
}

description = "Ultima Nexus JVM Adapter - Input adapter interfaces for projected read-side request handling."

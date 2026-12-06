plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description = "Ultima Nexus JVM Spring Service - Transactional service layer for projected read-side use cases."

dependencies {
    api(projects.applicationContractFilter)
    api(projects.applicationContractPagination)
    api(projects.applicationContractProjection)
    api(projects.applicationPortInputProjection)
    api(libs.spring.tx)
    implementation(projects.domainIdentifiable)
    runtimeOnly(libs.spring.core)
}

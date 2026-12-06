plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description = "Ultima Nexus JVM Spring Service - Transactional service layer for read-side use cases."

dependencies {
    api(projects.applicationContractReadable)
    api(projects.applicationPortInputReadable)
    api(projects.domainIdentifiable)
    api(libs.spring.tx)
    runtimeOnly(libs.spring.core)
}

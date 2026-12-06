plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description = "Ultima Nexus JVM Spring Data - Repository interfaces for write-side persistence with JPA."

dependencies {
    api(projects.domainIdentifiable)
    api(libs.spring.data.commons)
}

plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description = "Ultima Nexus JVM Spring Data - Repository fragments backing the body-driven bulk write batch primitives."

dependencies {
    api(projects.applicationPortOutputBulk)
    api(projects.springDataWritable)
    api(libs.spring.data.commons)
    implementation(projects.domainIdentifiable)
}

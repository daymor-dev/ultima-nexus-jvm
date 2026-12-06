plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description = "Ultima Nexus JVM Spring Data - Spring Data fragment for the join entity backing a many-to-many link."

dependencies {
    api(libs.spring.data.commons)
    api(libs.spring.data.jpa)
    implementation(projects.domainIdentifiable)
}

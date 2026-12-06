plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description = "Ultima Nexus JVM Spring MVC - Controller interfaces for paginated read-only endpoints (GET)."

dependencies {
    api(projects.adapterInputPagination)
    api(projects.applicationContractPagination)
    api(libs.spring.web)
    implementation(projects.domainIdentifiable)
}

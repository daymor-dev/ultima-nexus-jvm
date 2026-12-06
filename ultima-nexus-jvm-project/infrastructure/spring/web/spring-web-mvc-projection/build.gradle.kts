plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description = "Ultima Nexus JVM Spring MVC - Controller interfaces for projected read-only endpoints (GET)."

dependencies {
    api(projects.adapterInputProjection)
    api(projects.applicationContractFilter)
    api(projects.applicationContractPagination)
    api(projects.applicationContractProjection)
    api(projects.applicationContractSecurity)
    api(projects.springDataProjection)
    api(libs.jakarta.persistence.api)
    api(libs.spring.core)
    api(libs.spring.data.jpa)
    api(libs.spring.web)
    implementation(projects.applicationException)
    implementation(projects.domainIdentifiable)
    compileOnly(libs.jakarta.servlet.api)

    testImplementation(libs.assertj.core)
    testImplementation(libs.jakarta.servlet.api)
    testImplementation(libs.spring.test)
}

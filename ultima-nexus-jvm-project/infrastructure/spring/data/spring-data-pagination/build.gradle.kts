plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Spring Data - Paginated repository interfaces bridging Spring Data Pageable/Page/Window to framework-agnostic PageRequest/Page."

dependencies {
    api(projects.applicationContractPagination)
    api(projects.applicationPortOutputPagination)
    api(libs.jakarta.persistence.api)
    api(libs.spring.data.commons)
    api(libs.spring.data.jpa)
    implementation(projects.applicationException)
    implementation(projects.domainIdentifiable)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
}

plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Spring Data - Projected repository fragments returning Projection records via JPQL constructor expressions."

dependencies {
    api(projects.applicationContractPagination)
    api(projects.applicationContractProjection)
    api(projects.applicationPortOutputProjection)
    api(libs.jakarta.persistence.api)
    api(libs.spring.data.commons)
    api(libs.spring.data.jpa)
    implementation(projects.domainIdentifiable)
    implementation(projects.springDataPagination)

    testImplementation(testFixtures(projects.domainIdentifiable))
    testImplementation(libs.assertj.core)
}

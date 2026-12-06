plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    api(projects.applicationContractEvent)
    api(projects.applicationContractHistory)
    api(projects.applicationContractPagination)
    api(projects.applicationContractSecurity)
    api(projects.applicationContractTenancy)
    api(libs.jackson3.databind)
    api(libs.jakarta.validation.api)
    api(libs.spring.beans)
    api(libs.spring.tx)
    implementation(projects.annotationJvm)
    implementation(projects.applicationException)
    implementation(projects.domainIdentifiable)
    implementation(libs.jackson3.core)
    compileOnly(libs.spotbugs.annotations)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
    testRuntimeOnly(libs.junit.jupiter.engine)
}

description =
    "Ultima Nexus JVM Infrastructure - Audit-history backend-neutral core: the AuditedEntityRegistry naming which " +
        "entities keep a trail, the EntityEventHistoryBridge recording one revision per committed change, the " +
        "EntityStateExtractor reading an entity into the neutral recorded state, and the DisclosingHistoryPort " +
        "applying the caller's field restrictions to every revision read back."

plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    api(projects.applicationContractHistory)
    api(projects.applicationContractTenancy)
    api(projects.springHistory)
    api(projects.springWebMvcReadable)
    api(projects.springWebMvcWritable)
    api(libs.spring.web)
    implementation(projects.applicationContractPagination)

    testImplementation(projects.applicationContractEvent)
    testImplementation(projects.domainIdentifiable)
    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
    testRuntimeOnly(libs.junit.jupiter.engine)
}

description =
    "Ultima Nexus JVM Infrastructure - Audit-history web transport: the MvcControllerHistory base serving an " +
        "entity's recorded revisions at GET /{id}/history (paginated, newest first) and a single past revision at " +
        "GET /{id}/history/{revision}, read through the neutral disclosing HistoryPort and scoped to the caller's tenant, " +
        "and the MvcControllerHistoryRestore base putting an entity back to a revision at " +
        "POST /{id}/history/{revision}/restore through the entity's own replace."

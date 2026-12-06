plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    api(projects.applicationContractPrivacy)
    api(libs.spring.web)
    implementation(projects.annotationJvm)
    implementation(projects.applicationException)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testRuntimeOnly(libs.junit.jupiter.engine)
}

description =
    "Ultima Nexus JVM Infrastructure - Data-privacy web transport: the MvcControllerPrivacy base answering a data " +
        "subject's right of access at GET /privacy/subjects/{id}/export and their right to erasure at " +
        "POST /privacy/subjects/{id}/erase, reporting a lawfully withheld erasure as 409 Conflict rather than " +
        "silently leaving the retained data unmentioned."

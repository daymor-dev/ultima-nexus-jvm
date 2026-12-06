plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description =
    "Ultima Nexus JVM Export Example - Focused annotation-driven app showing @Export tabular downloads in isolation."

extra["featuresCovered"] =
    listOf("GenerateStack", "GenerateDto", "GenerateTests", "PersistJpa", "Export", "Queryable", "Secured", "OwnedBy")

dependencies {
    implementation("dev.daymor.ultimanexus.jvm:export-csv:${project.version}")
    runtimeOnly(libs.spring.security.oauth2.jose)
    runtimeOnly(libs.spring.security.oauth2.resource.server)

    functionalTestImplementation(libs.assertj.core)

    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
}

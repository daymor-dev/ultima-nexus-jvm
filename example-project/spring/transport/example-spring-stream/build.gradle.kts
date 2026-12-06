plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description =
    "Ultima Nexus JVM Stream Example - Focused annotation-driven app showing @ExposeStream live change feeds in isolation."

extra["featuresCovered"] =
    listOf(
        "GenerateStack",
        "GenerateDto",
        "GenerateTests",
        "PersistJpa",
        "Events",
        "ExposeStream",
        "ReadGrant",
        "Queryable",
        "Secured",
        "OwnedBy",
    )

dependencies {
    runtimeOnly(libs.spring.security.oauth2.jose)
    runtimeOnly(libs.spring.security.oauth2.resource.server)

    functionalTestImplementation(libs.assertj.core)
    functionalTestImplementation(libs.awaitility)

    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
}

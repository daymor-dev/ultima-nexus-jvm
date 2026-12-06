plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description =
    "Ultima Nexus JVM Schedule Example - Focused annotation-driven app showing @Schedule clock-driven use cases in isolation."

extra["featuresCovered"] =
    listOf(
        "GenerateStack",
        "GenerateDto",
        "GenerateTests",
        "Action",
        "Schedule",
        "Expires",
        "PurgeChildless",
        "Queryable",
    )

dependencies {

    functionalTestImplementation(libs.assertj.core)
    functionalTestImplementation(libs.awaitility)
    functionalTestImplementation(libs.spring.jdbc)

    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
}

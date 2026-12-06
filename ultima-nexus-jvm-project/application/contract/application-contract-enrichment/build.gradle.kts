plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    api(projects.applicationContractClient)
    api(projects.applicationContractEvent)
    api(projects.applicationContractJob)

    testImplementation(libs.assertj.core)
    testRuntimeOnly(libs.junit.jupiter.engine)
}

description =
    "Ultima Nexus JVM Application - Background AI enrichment contracts: the EnrichmentSource an application " +
        "implements to say which rows lack a value, which fields the model may see, how a batch answer splits " +
        "into rows and how a valid value is stored, and the EnrichmentDefinition that bounds it."

plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description =
    "Ultima Nexus JVM Sub-Resource Example - Focused annotation-driven app showing a sub-resource " +
        "endpoint on a DTO-generating entity, the pairing whose generated controller must resolve " +
        "its body type through the DTO topology rather than the persistence entity."

extra["featuresCovered"] =
    listOf("GenerateStack", "GenerateDto", "GenerateTests", "Relationship", "ExposeRest", "Queryable")

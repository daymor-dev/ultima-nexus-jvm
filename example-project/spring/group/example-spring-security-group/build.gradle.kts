plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description =
    "Ultima Nexus JVM Security-Group Example - Cross-feature app composing @Secured, @RestrictedField, @Masked."

extra["featuresCovered"] =
    listOf(
        "GenerateStack",
        "GenerateDto",
        "GenerateTests",
        "Queryable",
        "Secured",
        "RestrictedField",
        "Masked",
        "JsonColumn",
    )

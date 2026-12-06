plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description =
    "Ultima Nexus JVM Security Example - Focused annotation-driven app showing @Secured role-based access " +
        "and the @SecuredCrudApi bundle."

extra["featuresCovered"] =
    listOf(
        "GenerateStack",
        "GenerateDto",
        "GenerateTests",
        "Secured",
        "SecuredCrudApi",
        "CrudApi",
        "Queryable",
        "Observed",
    )

dependencies {
    implementation("dev.daymor.ultimanexus.jvm:application-contract-security:${project.version}")

    functionalTestImplementation(libs.assertj.core)
}

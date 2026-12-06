plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description =
    "Ultima Nexus JVM GraphQL Example - Focused annotation-driven app showing @ExposeGraphQl queries, mutations " +
        "and a change subscription served from the same use-case core as the REST transport, with @Secured roles " +
        "enforced per GraphQL operation."

extra["featuresCovered"] =
    listOf(
        "GenerateStack",
        "GenerateDto",
        "GenerateTests",
        "PersistJpa",
        "Events",
        "ExposeGraphQl",
        "Queryable",
        "Secured",
    )

dependencies {
    runtimeOnly(libs.spring.boot.starter.graphql)
    runtimeOnly(libs.spring.security.oauth2.jose)
    runtimeOnly(libs.spring.security.oauth2.resource.server)

    functionalTestImplementation(libs.assertj.core)
    functionalTestImplementation(libs.spring.graphql.test)
}

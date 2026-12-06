plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description =
    "Ultima Nexus JVM Federated Login Example - Focused annotation-driven app showing OAuth2/OIDC social sign-in " +
        "resolved to the application's own accounts."

dependencies {
    runtimeOnly("dev.daymor.ultimanexus.jvm:starter-spring-api-rate-limit:${project.version}")
    runtimeOnly(libs.spring.boot.security.oauth2.client)
    runtimeOnly(libs.spring.security.oauth2.client)
    runtimeOnly(libs.spring.security.oauth2.jose)
    runtimeOnly(libs.spring.security.oauth2.resource.server)
}

extra["featuresCovered"] = listOf("GenerateStack", "GenerateDto", "GenerateTests", "Secured")

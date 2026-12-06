plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description =
    "Ultima Nexus JVM Reactive Federated Login Example - Focused annotation-driven WebFlux + R2DBC app showing " +
        "OAuth2/OIDC social sign-in resolved to the application's own accounts through a non-blocking account link."

dependencies {
    implementation("dev.daymor.ultimanexus.jvm:reactor-flow:${project.version}")
    implementation(libs.reactor.core)
    runtimeOnly("dev.daymor.ultimanexus.jvm:starter-spring-api-rate-limit-reactive:${project.version}")
    runtimeOnly("dev.daymor.ultimanexus.jvm:starter-spring-migrations-flyway:${project.version}")
    runtimeOnly(libs.postgresql)
    runtimeOnly(libs.r2dbc.postgresql)
    runtimeOnly(libs.spring.boot.security.oauth2.client)
    runtimeOnly(libs.spring.security.oauth2.client)
    runtimeOnly(libs.spring.security.oauth2.jose)
    runtimeOnly(libs.spring.security.oauth2.resource.server)

    functionalTestRuntimeOnly(libs.testcontainers.r2dbc)
}

extra["featuresCovered"] =
    listOf("GenerateStack", "GenerateDto", "GenerateTests", "PersistR2dbc", "ExposeReactiveRest", "Secured")

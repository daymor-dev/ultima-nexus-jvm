plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description =
    "Ultima Nexus JVM Performance Example - The performance archetype end to end: WebFlux + R2DBC over " +
        "Netty with reflection-free DSL-JSON serialization, including a to-one association the framework " +
        "maps itself because Spring Data R2DBC maps none."

extra["featuresCovered"] = listOf("GenerateStack", "GenerateTests", "Queryable", "Relationship", "ExposeReactiveRest")

dependencies {
    runtimeOnly("dev.daymor.ultimanexus.jvm:starter-spring-migrations-flyway:${project.version}")
    runtimeOnly(libs.postgresql)
    runtimeOnly(libs.r2dbc.postgresql)

    functionalTestImplementation(libs.assertj.core)
    functionalTestRuntimeOnly(libs.testcontainers.postgresql)
}

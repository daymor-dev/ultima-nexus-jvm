plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description =
    "Ultima Nexus JVM Reactive Schema Tenancy Example - a @TenantScoped(strategy = \"SCHEMA\") entity persisted " +
        "through R2DBC and served over WebFlux: every tenant's rows live in a schema of its own, the framework " +
        "routes each connection to the schema of the tenant the request names, a request naming no tenant is " +
        "refused, and a tenant named like a shared schema never reaches it."

extra["featuresCovered"] =
    listOf(
        "GenerateStack",
        "GenerateTests",
        "TenantScoped",
        "PersistR2dbc",
        "GenerateMigration",
        "Queryable",
        "Aggregatable",
        "Unique",
        "ExposeReactiveRest",
        "StoreFile",
    )

dependencies {
    implementation("dev.daymor.ultimanexus.jvm:application-contract-file:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:reactor-flow:${project.version}")
    implementation(libs.reactor.core)
    compileOnly("dev.daymor.ultimanexus.jvm:starter-spring-reactive-test:${project.version}")
    runtimeOnly("dev.daymor.ultimanexus.jvm:configuration-spring-tenancy:${project.version}")
    runtimeOnly("dev.daymor.ultimanexus.jvm:file-reconcile:${project.version}")
    runtimeOnly("dev.daymor.ultimanexus.jvm:starter-spring-file-local:${project.version}")
    runtimeOnly("dev.daymor.ultimanexus.jvm:starter-spring-migrations-flyway:${project.version}")
    runtimeOnly(libs.postgresql)
    runtimeOnly(libs.r2dbc.postgresql)

    functionalTestImplementation("dev.daymor.ultimanexus.jvm:application-contract-tenancy:${project.version}")
    functionalTestImplementation("dev.daymor.ultimanexus.jvm:file-reconcile:${project.version}")
    functionalTestImplementation(libs.assertj.core)
    functionalTestImplementation(libs.spring.boot.starter.test)
    functionalTestImplementation(libs.spring.boot.starter.webflux)
    functionalTestRuntimeOnly(libs.testcontainers.postgresql)
    functionalTestRuntimeOnly(libs.testcontainers.r2dbc)

    integrationTestImplementation("dev.daymor.ultimanexus.jvm:starter-spring-reactive-test:${project.version}")

    testRuntimeOnly("dev.daymor.ultimanexus.jvm:starter-spring-reactive-test:${project.version}")
}

plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description =
    "Ultima Nexus JVM Reactive Tenancy Example - @TenantScoped entities persisted through R2DBC and served over " +
        "WebFlux and reactive messaging under the row-level strategy: every statement the generated adapters run " +
        "states the tenant of the pipeline that subscribes it, two tenants hold rows with the same unique codes, " +
        "another tenant's row answers like a missing one on every route, and a request naming no tenant is refused."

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
        "Bulk",
        "History",
        "Relationship",
        "StoreFile",
        "ExposeReactiveRest",
        "ExposeReactiveMessaging",
        "ExposeGraphQl",
        "Action",
        "Schedule",
        "BusinessKey",
    )

dependencies {
    implementation("dev.daymor.ultimanexus.jvm:application-contract-file:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:application-contract-schedule:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:application-contract-tenancy:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:reactor-flow:${project.version}")
    implementation(libs.reactor.core)
    compileOnly("dev.daymor.ultimanexus.jvm:starter-spring-reactive-test:${project.version}")
    runtimeOnly("dev.daymor.ultimanexus.jvm:configuration-spring-tenancy:${project.version}")
    runtimeOnly("dev.daymor.ultimanexus.jvm:starter-spring-file-local:${project.version}")
    runtimeOnly("dev.daymor.ultimanexus.jvm:starter-spring-migrations-flyway:${project.version}")
    runtimeOnly(libs.postgresql)
    runtimeOnly(libs.r2dbc.postgresql)
    runtimeOnly(libs.spring.boot.starter.graphql)

    functionalTestImplementation("dev.daymor.ultimanexus.jvm:application-contract-event:${project.version}")
    functionalTestImplementation(libs.assertj.core)
    functionalTestImplementation(libs.awaitility)
    functionalTestImplementation(libs.spring.boot.starter.test)
    functionalTestImplementation(libs.spring.boot.starter.webflux)
    functionalTestImplementation(libs.spring.cloud.stream)
    functionalTestImplementation(libs.spring.cloud.stream.test.binder)
    functionalTestImplementation(libs.spring.graphql.test)
    functionalTestImplementation(platform(libs.spring.cloud.dependencies))
    functionalTestRuntimeOnly("dev.daymor.ultimanexus.jvm:configuration-spring-messaging:${project.version}")
    functionalTestRuntimeOnly(libs.testcontainers.postgresql)
    functionalTestRuntimeOnly(libs.testcontainers.r2dbc)

    integrationTestImplementation("dev.daymor.ultimanexus.jvm:starter-spring-reactive-test:${project.version}")

    testRuntimeOnly("dev.daymor.ultimanexus.jvm:starter-spring-reactive-test:${project.version}")
}

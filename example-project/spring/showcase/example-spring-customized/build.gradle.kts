plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
    alias(libs.plugins.ultimanexus.jvm.bundle.application.with.jooq)
}

description = "Ultima Nexus JVM Customized Example - Tier 1 annotations with " + "custom base types for full control."

extra["featuresCovered"] =
    listOf(
        "BusinessKey",
        "GenerateEntity",
        "GenerateRepository",
        "GenerateOutputPort",
        "GenerateService",
        "GenerateInputAdapter",
        "GenerateController",
        "GenerateStack",
        "GenerateApplication",
        "GenerateDto",
        "GenerateTests",
        "GenerateClient",
        "GenerateFrontend",
        "UiAction",
        "GeneratePage",
        "GenerateMigration",
        "RetiredColumn",
        "ValueObject",
        "Queryable",
        "Patch",
        "Bulk",
        "Async",
        "Action",
        "StateMachine",
        "Transition",
        "Events",
        "ExposeMessaging",
        "ExposeCli",
        "Secured",
        "PreAuth",
        "RestrictedField",
        "Masked",
        "Cached",
        "Observed",
        "Logged",
        "CallHttp",
        "CallAi",
        "PersistJpa",
        "PersistJooq",
        "PersistencePolicy",
        "StoreFile",
        "BatchImport",
        "BatchExport",
        "BatchJob",
        "ApiMeta",
        "Schedule",
        "Export",
        "SendNotification",
        "History",
        "ExposeRest",
        "ApiInfo",
        "ProblemType",
        "Filter",
        "Id",
        "CompositeKey",
        "Persistence",
        "JsonColumn",
    )

jooqCodegenConfig {
    basePackage = "dev.daymor.ultimanexus.jvm.example.spring.crud.customized.jooq"
    schemaFromAnnotationProcessor = true
    schemaProcessorOption = "ultimanexus.persist.phase=migrations"
}

dependencies {
    implementation("dev.daymor.ultimanexus.jvm:application-contract-batch:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:application-contract-client:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:application-contract-file:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:cli:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:configuration-spring-batch:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:configuration-spring-cli:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:configuration-spring-client:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:configuration-spring-file:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:configuration-spring-persistence:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:configuration-spring-web-mvc-exception:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:export-csv:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:export-excel:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:file-storage-local:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:spring-batch-file:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:starter-spring-ai:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:starter-spring-api-openapi:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:starter-spring-cache-caffeine:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:starter-spring-persistence-jooq:${project.version}")
    implementation(libs.spring.batch.core)
    implementation(libs.spring.batch.infrastructure)
    implementation(libs.spring.boot.batch)
    implementation(libs.spring.boot.starter.actuator)
    implementation(libs.spring.cloud.stream)
    implementation(platform(libs.spring.cloud.dependencies))
    compileOnly(libs.spring.security.core)
    compileOnly(libs.vaadin.browserless.test.spring)
    runtimeOnly("dev.daymor.ultimanexus.jvm:configuration-spring-messaging:${project.version}")
    runtimeOnly("dev.daymor.ultimanexus.jvm:starter-spring-migrations-flyway:${project.version}")
    runtimeOnly("dev.daymor.ultimanexus.jvm:starter-spring-migrations-liquibase:${project.version}")

    functionalTestImplementation("dev.daymor.ultimanexus.jvm:application-contract-client:${project.version}")
    functionalTestImplementation("dev.daymor.ultimanexus.jvm:application-contract-event:${project.version}")
    functionalTestImplementation("dev.daymor.ultimanexus.jvm:client-transport-rest:${project.version}")
    functionalTestImplementation("dev.daymor.ultimanexus.jvm:configuration-spring-security-filter-chain:${project.version}")
    functionalTestImplementation("dev.daymor.ultimanexus.jvm:event-outbox:${project.version}")
    functionalTestImplementation(libs.assertj.core)
    functionalTestImplementation(libs.awaitility)
    functionalTestImplementation(libs.flyway.core)
    functionalTestImplementation(libs.spring.cloud.stream.test.binder)
    functionalTestImplementation(libs.spring.jdbc)
    functionalTestImplementation(libs.spring.security.config)
    functionalTestImplementation(libs.spring.security.web)
    functionalTestRuntimeOnly(libs.aspectjweaver)
    functionalTestRuntimeOnly(libs.micrometer.observation)
    functionalTestRuntimeOnly(libs.spring.boot.security)
    functionalTestRuntimeOnly(libs.vaadin.browserless.test.spring)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
}

tasks.withType<Javadoc>().configureEach {
    (options as StandardJavadocDocletOptions).addStringOption("tag", "example.label:t:OpenAPI schema example:")
}

dependencyAnalysis {
    issues {
        onUnusedDependencies {
            exclude("org.springframework.boot:spring-boot-batch")
            exclude("org.springframework.boot:spring-boot-starter-actuator")
            exclude("org.springframework.cloud:spring-cloud-stream")
        }
    }
}

tasks.named<JavaCompile>("compileJava") {
    options.compilerArgs.add("-Aultimanexus.migration.frameworkTables=transition-history")
}

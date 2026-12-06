plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
    alias(libs.plugins.ultimanexus.jvm.bundle.application.with.jooq)
}

description =
    "Ultima Nexus JVM Relational Tenancy Example - @TenantScoped entities persisted through Spring Data JDBC " +
        "and jOOQ: every statement the generated adapters run states the request's tenant, a request " +
        "naming no tenant is refused, the files of a row are served only to its tenant, and the generated " +
        "htmx screens work on both stores."

extra["featuresCovered"] =
    listOf(
        "GenerateStack",
        "GenerateTests",
        "GenerateFrontend",
        "TenantScoped",
        "PersistJdbc",
        "PersistJooq",
        "GenerateMigration",
        "Queryable",
        "Aggregatable",
        "Relationship",
        "Unique",
        "ExposeRest",
        "StoreFile",
    )

jooqCodegenConfig {
    basePackage = "dev.daymor.ultimanexus.jvm.example.spring.crud.tenancyrelational.jooq"
    schemaFromAnnotationProcessor = true
    schemaProcessorOption = "ultimanexus.persist.phase=migrations"
}

tasks.named<JavaCompile>("compileJava") { options.compilerArgs.add("-Aultimanexus.tenancy.resolver=CLAIM") }

dependencies {
    implementation("dev.daymor.ultimanexus.jvm:application-contract-file:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:configuration-spring-file:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:configuration-spring-persistence:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:file-storage-local:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:starter-spring-persistence-jdbc:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:starter-spring-persistence-jooq:${project.version}")
    runtimeOnly("dev.daymor.ultimanexus.jvm:configuration-spring-tenancy:${project.version}")
    runtimeOnly("dev.daymor.ultimanexus.jvm:file-reconcile:${project.version}")
    runtimeOnly("dev.daymor.ultimanexus.jvm:starter-spring-migrations-flyway:${project.version}")

    functionalTestImplementation("dev.daymor.ultimanexus.jvm:file-reconcile:${project.version}")
    functionalTestImplementation(libs.assertj.core)
}

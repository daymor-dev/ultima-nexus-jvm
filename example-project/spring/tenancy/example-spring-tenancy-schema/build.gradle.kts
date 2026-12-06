plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
    alias(libs.plugins.ultimanexus.jvm.bundle.application.with.jooq)
}

description =
    "Ultima Nexus JVM Schema Tenancy Example - @TenantScoped(strategy = \"SCHEMA\") entities persisted through " +
        "Spring Data JDBC and jOOQ: every tenant's rows live in a schema of its own, the framework routes each " +
        "connection to the schema of the request's tenant, a request naming no tenant is refused, and a tenant " +
        "named like a shared schema never reaches it."

extra["featuresCovered"] =
    listOf(
        "GenerateStack",
        "GenerateTests",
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
    basePackage = "dev.daymor.ultimanexus.jvm.example.spring.crud.tenancyschema.jooq"
    schemaFromAnnotationProcessor = true
    schemaProcessorOption = "ultimanexus.persist.phase=migrations"
}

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

    functionalTestImplementation("dev.daymor.ultimanexus.jvm:application-contract-tenancy:${project.version}")
    functionalTestImplementation("dev.daymor.ultimanexus.jvm:file-reconcile:${project.version}")
    functionalTestImplementation(libs.assertj.core)
}

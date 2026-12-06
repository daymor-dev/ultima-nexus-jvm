plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
    alias(libs.plugins.ultimanexus.jvm.feature.jooq.codegen)
}

description =
    "Ultima Nexus JVM Owned-By Example - Focused annotation-driven app showing @OwnedBy row-level ownership " +
        "on the JPA, Spring Data JDBC and jOOQ stores."

extra["featuresCovered"] =
    listOf(
        "GenerateStack",
        "GenerateDto",
        "BusinessKey",
        "GenerateTests",
        "Queryable",
        "Secured",
        "OwnedBy",
        "OwnedThrough",
        "ReadGrant",
        "History",
        "TransitionBy",
        "Relationship",
        "Bulk",
        "PersistJdbc",
        "PersistJooq",
        "StoreFile",
        "Cached",
    )

jooqCodegenConfig {
    basePackage = "dev.daymor.ultimanexus.jvm.example.spring.crud.ownedby.jooq"
    schemaFromAnnotationProcessor = true
    schemaProcessorOption = "ultimanexus.persist.phase=migrations"
}

dependencies {
    implementation("dev.daymor.ultimanexus.jvm:application-contract-file:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:configuration-spring-file:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:configuration-spring-persistence:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:file-storage-local:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:starter-spring-cache-caffeine:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:starter-spring-persistence-jdbc:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:starter-spring-persistence-jooq:${project.version}")
    runtimeOnly("dev.daymor.ultimanexus.jvm:configuration-spring-mvc-idempotency:${project.version}")
    runtimeOnly("dev.daymor.ultimanexus.jvm:starter-spring-migrations-flyway:${project.version}")
}

plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
    alias(libs.plugins.ultimanexus.jvm.bundle.application.with.jooq)
}

description =
    "Ultima Nexus JVM jOOQ Persistence Example - Focused annotation-driven app showing @PersistJooq, " +
        "including to-one and many-to-many relationships, and file attachments over the jOOQ-backed " +
        "metadata repository."

extra["featuresCovered"] =
    listOf(
        "GenerateStack",
        "GenerateTests",
        "PersistJooq",
        "GenerateMigration",
        "Queryable",
        "StoreFile",
        "BusinessKey",
    )

jooqCodegenConfig {
    basePackage = "dev.daymor.ultimanexus.jvm.example.spring.crud.persistencejooq.jooq"
    schemaFromAnnotationProcessor = true
    schemaProcessorOption = "ultimanexus.persist.phase=migrations"
}

apply(from = file("../../../../gradle/verify-no-jpa.gradle.kts"))

dependencies {
    implementation("dev.daymor.ultimanexus.jvm:application-contract-file:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:configuration-spring-file:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:configuration-spring-persistence:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:file-storage-local:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:starter-spring-persistence-jooq:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:starter-spring-relational-backend:${project.version}")
    runtimeOnly("dev.daymor.ultimanexus.jvm:starter-spring-migrations-flyway:${project.version}")
}

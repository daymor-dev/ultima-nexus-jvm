plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
    alias(libs.plugins.ultimanexus.jvm.bundle.application.with.jooq)
}

description =
    "Ultima Nexus JVM Persistence Group Example - Cross-feature app composing @PersistJpa, @PersistJooq, " +
        "and @GenerateMigration: JPA- and jOOQ-backed entities coexisting behind the same neutral output port."

extra["featuresCovered"] = listOf("GenerateStack", "GenerateTests", "PersistJpa", "PersistJooq", "GenerateMigration")

jooqCodegenConfig {
    basePackage = "dev.daymor.ultimanexus.jvm.example.spring.crud.persistencegroup.jooq"
    schemaFromAnnotationProcessor = true
    schemaProcessorOption = "ultimanexus.persist.phase=migrations"
}

dependencies {
    implementation("dev.daymor.ultimanexus.jvm:configuration-spring-persistence:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:starter-spring-persistence-jooq:${project.version}")
    runtimeOnly("dev.daymor.ultimanexus.jvm:starter-spring-migrations-flyway:${project.version}")
}

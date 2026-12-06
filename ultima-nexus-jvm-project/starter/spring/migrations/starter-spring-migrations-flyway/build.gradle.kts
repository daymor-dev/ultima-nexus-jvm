plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.starter)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.library)
}

description =
    "Ultima Nexus JVM Starter - Opt-in Flyway database migrations. Pulls in the Spring Boot Flyway starter and the " +
        "PostgreSQL dialect module so the migrations generated from your annotated entities run at startup. Spring " +
        "Boot 4 modularized its auto-configuration, so the bare flyway-core dependency no longer activates Flyway; " +
        "this starter wires the migration runner for you. The generated scripts live under classpath:/META-INF/db/" +
        "migration, which the framework's auto-config points spring.flyway.locations at by default."

dependencies {
    api(projects.configurationSpringMigration)
    api(libs.spring.boot.starter.flyway)
    api(libs.flyway.database.postgresql)
}

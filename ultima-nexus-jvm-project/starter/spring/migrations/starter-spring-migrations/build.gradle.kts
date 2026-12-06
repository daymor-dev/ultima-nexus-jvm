plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.starter)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.library)
}

description =
    "Ultima Nexus JVM Starter - Migrations family: aggregates every schema-migration backend leaf (Flyway and " +
        "Liquibase) so a consumer adopts the whole migration capability with one dependency. A consumer normally " +
        "picks ONE backend leaf; this family is for build setups that select the runner per environment."

dependencies {
    api(projects.starterSpringMigrationsFlyway)
    api(projects.starterSpringMigrationsLiquibase)
}

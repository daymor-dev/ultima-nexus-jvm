plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.starter)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.library)
}

description =
    "Ultima Nexus JVM Starter - Opt-in Liquibase database migrations. Pulls in the Spring Boot Liquibase starter so " +
        "the changelog generated from your annotated entities runs at startup. Spring Boot 4 modularized its " +
        "auto-configuration, so the bare liquibase-core dependency no longer activates Liquibase; this starter wires " +
        "the migration runner for you. The generated changelog lives at classpath:/META-INF/db/changelog/" +
        "db.changelog-master.sql, which the framework's auto-config points spring.liquibase.change-log at by default."

dependencies {
    api(projects.configurationSpringMigration)
    api(libs.spring.boot.starter.liquibase)
}

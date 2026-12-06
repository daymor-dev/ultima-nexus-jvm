plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.starter)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.library)
}

description =
    "Ultima Nexus JVM Starter - Spring Data JDBC persistence backend. Bundles the framework's JDBC persistence " +
        "runtime (the JdbcQueryExecutor the generated JDBC output adapter delegates to) and Spring Boot's Spring " +
        "Data JDBC starter, which auto-configures the JdbcAggregateTemplate over the application data source. Add " +
        "it when an entity is annotated @PersistJdbc so its generated adapter has the JDBC runtime and a wired " +
        "aggregate template at startup."

dependencies {
    api(projects.starterSpringBase)
    api(projects.jdbcPersistence)
    api(projects.configurationSpringAuditing)
    api(projects.relationalPersistence)
    api(libs.spring.boot.starter.data.jdbc)
}

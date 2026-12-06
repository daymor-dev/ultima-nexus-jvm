plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.starter)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.library)
}

description =
    "Ultima Nexus JVM Starter - jOOQ persistence backend. Bundles the framework's jOOQ persistence runtime (the " +
        "JooqQueryExecutor and JooqConditionFactory the generated jOOQ output adapter delegates to) and Spring Boot's " +
        "jOOQ starter, which auto-configures the DSLContext over the application data source. Add it when an entity " +
        "is annotated @PersistJooq so its generated adapter has the jOOQ runtime and a wired DSLContext at startup."

dependencies {
    api(projects.starterSpringBase)
    api(projects.jooqPersistence)
    api(projects.configurationSpringAuditing)
    api(projects.relationalPersistence)
    api(libs.spring.boot.starter.jooq)
}

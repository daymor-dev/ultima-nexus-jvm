plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.starter)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.library)
}

description =
    "Ultima Nexus JVM Starter - JPA persistence backend. Bundles Hibernate, Jakarta Persistence and Spring Data " +
        "JPA with the framework's JPA runtime: the Specification-based filter, the entity-manager bridges for " +
        "pagination, natural-id lookup and filtered writes, and the on-the-fly projection. Add it when an entity is " +
        "annotated @PersistJpa (the classic archetypes already do). An application kept entirely on Spring Data " +
        "JDBC, jOOQ or R2DBC does not add it and carries no JPA jar."

dependencies {
    api(projects.starterSpringBase)
    api(projects.configurationSpringFilter)
    api(projects.configurationSpringNaturalid)
    api(projects.configurationSpringProjection)
    api(projects.springDataFilter)
    api(projects.springDataLink)
    api(projects.springDataNaturalid)
    api(projects.springDataPagination)
    api(projects.springDataProjection)
    api(projects.springWebMvcProjection)
    api(libs.hibernate.core)
    api(libs.jakarta.persistence.api)
    api(libs.spring.data.jpa)
}

plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.starter)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.library)
}

description =
    "Ultima Nexus JVM Archetype - RELATIONAL BACKEND: the classic Spring MVC REST backend on a relational store " +
        "that is not JPA (Spring Data JDBC or jOOQ), with security, tenancy, validation and CORS pre-wired and no " +
        "JPA, Hibernate or Spring Data JPA jar on the classpath. Add starter-spring-persistence-jdbc or " +
        "starter-spring-persistence-jooq next to it for the store's own runtime."

dependencies {
    api(projects.starterSpringBase)
    api(projects.configurationSpringCors)
    api(projects.configurationSpringGrpcSecurity)
    api(projects.configurationSpringSecurity)
    api(projects.configurationSpringSecurityFilterChain)
    api(projects.configurationSpringTenancy)
    api(projects.configurationSpringValidation)
    api(libs.jsr305)
    api(libs.spring.boot.starter.web)
    runtimeOnly(libs.postgresql)
}

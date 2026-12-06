plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.starter)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.library)
}

description =
    "Ultima Nexus JVM Archetype - CLASSIC BACKEND: an opinionated, backend-only Spring MVC REST API on the " +
        "traditional stack (Spring MVC + JPA/Hibernate + Jackson) with PostgreSQL, security, tenancy, validation, " +
        "auditing, and CORS pre-wired. One dependency for a full classic REST backend; no frontend."

dependencies {
    api(projects.starterSpringBase)
    api(projects.starterSpringPersistenceJpa)
    api(projects.configurationSpringCors)
    api(projects.configurationSpringGrpcSecurity)
    api(projects.configurationSpringJpaAuditing)
    api(projects.configurationSpringJpaBatching)
    api(projects.configurationSpringSecurity)
    api(projects.configurationSpringSecurityFilterChain)
    api(projects.configurationSpringTenancy)
    api(projects.configurationSpringValidation)
    api(libs.jsr305)
    api(libs.spring.boot.starter.data.jpa)
    api(libs.spring.boot.starter.web)
    runtimeOnly(libs.jackson3.datatype.hibernate7)
    runtimeOnly(libs.postgresql)
}

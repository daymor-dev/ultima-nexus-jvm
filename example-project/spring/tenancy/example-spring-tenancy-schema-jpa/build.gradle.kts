plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description =
    "Ultima Nexus JVM JPA Schema Tenancy Example - a @TenantScoped(strategy = \"SCHEMA\") entity persisted through " +
        "JPA: every tenant's rows live in a schema of its own, Hibernate and the framework borrow every connection " +
        "from one routing data source, a request naming no tenant is refused, and a tenant named like a shared " +
        "schema never reaches it."

extra["featuresCovered"] =
    listOf("GenerateStack", "GenerateTests", "TenantScoped", "GenerateMigration", "Queryable", "Unique", "ExposeRest")

dependencies {
    runtimeOnly("dev.daymor.ultimanexus.jvm:configuration-spring-tenancy:${project.version}")
    runtimeOnly("dev.daymor.ultimanexus.jvm:starter-spring-migrations-flyway:${project.version}")

    functionalTestImplementation("dev.daymor.ultimanexus.jvm:application-contract-tenancy:${project.version}")
    functionalTestImplementation(libs.assertj.core)
}

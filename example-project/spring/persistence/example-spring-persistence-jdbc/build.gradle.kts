plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description =
    "Ultima Nexus JVM Spring Data JDBC Persistence Example - Focused annotation-driven app showing " +
        "@PersistJdbc, the blocking non-ORM relational backend."

extra["featuresCovered"] =
    listOf(
        "GenerateStack",
        "GenerateTests",
        "PersistJdbc",
        "GenerateMigration",
        "Queryable",
        "Aggregatable",
        "Groupable",
        "Searchable",
        "Relationship",
        "ExposeRest",
        "BusinessKey",
    )

apply(from = file("../../../../gradle/verify-no-jpa.gradle.kts"))

dependencies {
    implementation("dev.daymor.ultimanexus.jvm:configuration-spring-persistence:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:starter-spring-persistence-jdbc:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:starter-spring-relational-backend:${project.version}")
    runtimeOnly("dev.daymor.ultimanexus.jvm:starter-spring-migrations-flyway:${project.version}")
}

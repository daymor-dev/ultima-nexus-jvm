val jpaModules =
    setOf(
        "jakarta.persistence:jakarta.persistence-api",
        "org.hibernate.orm:hibernate-core",
        "org.springframework.data:spring-data-jpa",
        "org.springframework:spring-orm",
        "org.springframework.boot:spring-boot-hibernate",
        "org.springframework.boot:spring-boot-data-jpa",
        "org.springframework.boot:spring-boot-starter-data-jpa",
        "org.springframework.boot:spring-boot-starter-hibernate",
    )

val runtimeModules: Provider<List<String>> =
    configurations.named("runtimeClasspath").map { runtime ->
        runtime.incoming.resolutionResult.allComponents.mapNotNull { component ->
            (component.id as? ModuleComponentIdentifier)?.let { "${it.group}:${it.module}" }
        }
    }

val verifyNoJpaOnRuntimeClasspath =
    tasks.register("verifyNoJpaOnRuntimeClasspath") {
        group = "verification"
        description = "Fails if a JPA, Hibernate ORM or Spring Data JPA module is on the runtime classpath."
        val modules = runtimeModules
        val banned = jpaModules
        inputs.property("runtimeModules", modules)
        inputs.property("bannedModules", banned)
        doLast {
            val found = modules.get().filter { it in banned }.sorted()
            check(found.isEmpty()) {
                "This application is JPA-free, but its runtime classpath carries: ${found.joinToString()}. " +
                    "Run `dependencyInsight --configuration runtimeClasspath --dependency <module>` to see which " +
                    "starter brought it."
            }
        }
    }

tasks.matching { it.name == "check" || it.name == "qualityGate" }.configureEach {
    dependsOn(verifyNoJpaOnRuntimeClasspath)
}

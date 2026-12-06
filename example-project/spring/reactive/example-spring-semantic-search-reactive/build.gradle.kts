plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description =
    "Ultima Nexus JVM Reactive Semantic-Search Example - Focused WebFlux + R2DBC app showing the semantic-search " +
        "endpoint over a pgvector store kept in step with the notes by the embedding indexer: GET " +
        "/api/notes/semantic-search embeds the query through the (governed) " +
        "embedding port, caches the query vector, and ranks inside the signed-in caller's own notes only, with typed " +
        "answers for an unavailable AI, a spent quota and nothing embedded yet. Team memos are tenant-scoped: " +
        "GET /api/memos/semantic-search ranks, counts and caches inside the tenant of the caller's token only. " +
        "Topics carry generated suites that boot the reactive stack with the servlet API on the class path."

extra["featuresCovered"] =
    listOf(
        "GenerateStack",
        "GenerateDto",
        "GenerateTests",
        "PersistR2dbc",
        "ExposeReactiveRest",
        "Secured",
        "OwnedBy",
        "EmbeddingSource",
    )

tasks.named<JavaCompile>("compileJava") { options.compilerArgs.add("-Aultimanexus.tenancy.resolver=CLAIM") }

dependencies {
    implementation("dev.daymor.ultimanexus.jvm:application-contract-ai:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:application-contract-embedding:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:application-contract-security:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:application-contract-tenancy:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:application-exception:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:configuration-spring-ai-semantic-search:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:reactor-flow:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:spring-security-reactive:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:spring-webflux-service:${project.version}")
    implementation(libs.reactor.core)
    implementation(libs.spring.r2dbc)
    runtimeOnly("dev.daymor.ultimanexus.jvm:configuration-spring-ai-embedding-indexer:${project.version}")
    runtimeOnly("dev.daymor.ultimanexus.jvm:configuration-spring-tenancy:${project.version}")
    runtimeOnly("dev.daymor.ultimanexus.jvm:spring-tenancy-reactive:${project.version}")
    runtimeOnly("dev.daymor.ultimanexus.jvm:starter-spring-migrations-flyway:${project.version}")
    runtimeOnly(libs.postgresql)
    runtimeOnly(libs.r2dbc.postgresql)
    runtimeOnly(libs.spring.security.oauth2.jose)
    runtimeOnly(libs.spring.security.oauth2.resource.server)

    functionalTestImplementation("dev.daymor.ultimanexus.jvm:ai-embedding-indexer:${project.version}")
    functionalTestImplementation("dev.daymor.ultimanexus.jvm:application-contract-ai:${project.version}")
    functionalTestImplementation("dev.daymor.ultimanexus.jvm:application-contract-tenancy:${project.version}")
    functionalTestImplementation("dev.daymor.ultimanexus.jvm:reactor-flow:${project.version}")
    functionalTestImplementation("dev.daymor.ultimanexus.jvm:spring-security-reactive:${project.version}")
    functionalTestImplementation(libs.assertj.core)
    functionalTestImplementation(libs.awaitility)
    functionalTestImplementation(libs.reactor.core)
    functionalTestImplementation(libs.spring.boot.starter.test)
    functionalTestImplementation(libs.spring.boot.starter.webflux)
    functionalTestImplementation(libs.spring.r2dbc)
    functionalTestRuntimeOnly(libs.testcontainers.postgresql)
    functionalTestRuntimeOnly(libs.testcontainers.r2dbc)
}

tasks.named<Test>("functionalTest") { systemProperty("ultima-nexus.test.postgres.image", "pgvector/pgvector:pg17") }

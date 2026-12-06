plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description =
    "Ultima Nexus JVM Reactive Example - Annotation-driven WebFlux + R2DBC CRUD application, served over REST, messaging and GraphQL."

extra["featuresCovered"] =
    listOf(
        "GenerateStack",
        "GenerateDto",
        "GenerateTests",
        "StateMachine",
        "Transition",
        "StoreFile",
        "ImageRenditions",
        "Derive",
        "Events",
        "History",
        "GenerateFrontend",
        "PersonalData",
        "Secured",
        "OwnedBy",
        "OwnedThrough",
        "ReadGrant",
        "TransitionBy",
        "Relationship",
        "ExposeReactiveRest",
        "Bulk",
        "ExposeReactiveMessaging",
        "Action",
        "ExposeStream",
        "Queryable",
        "Searchable",
        "Groupable",
        "Aggregatable",
        "RateLimit",
        "ExposeGraphQl",
        "EnrichmentSource",
        "BusinessKey",
    )

dependencies {
    implementation("dev.daymor.ultimanexus.jvm:application-contract-ai:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:application-contract-enrichment:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:application-contract-event:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:application-contract-file:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:application-contract-filter:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:application-contract-job:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:application-contract-projection:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:application-contract-schedule:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:application-contract-security:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:file-reconcile:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:reactor-flow:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:starter-spring-api-openapi-reactive:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:starter-spring-api-rate-limit-reactive:${project.version}")
    implementation(libs.reactor.core)
    compileOnly("dev.daymor.ultimanexus.jvm:starter-spring-reactive-test:${project.version}")
    runtimeOnly("dev.daymor.ultimanexus.jvm:configuration-spring-ai-enrichment:${project.version}")
    runtimeOnly("dev.daymor.ultimanexus.jvm:configuration-spring-ai-quota:${project.version}")
    runtimeOnly("dev.daymor.ultimanexus.jvm:starter-spring-ai:${project.version}")
    runtimeOnly("dev.daymor.ultimanexus.jvm:starter-spring-api-admin:${project.version}")
    runtimeOnly("dev.daymor.ultimanexus.jvm:starter-spring-file-image-ffmpeg:${project.version}")
    runtimeOnly("dev.daymor.ultimanexus.jvm:starter-spring-file-local:${project.version}")
    runtimeOnly("dev.daymor.ultimanexus.jvm:starter-spring-migrations-flyway:${project.version}")
    runtimeOnly(libs.postgresql)
    runtimeOnly(libs.r2dbc.postgresql)
    runtimeOnly(libs.spring.boot.starter.graphql)
    runtimeOnly(libs.spring.security.oauth2.jose)
    runtimeOnly(libs.spring.security.oauth2.resource.server)

    functionalTestImplementation("dev.daymor.ultimanexus.jvm:spring-security-reactive:${project.version}")
    functionalTestImplementation(libs.assertj.core)
    functionalTestImplementation(libs.awaitility)
    functionalTestImplementation(libs.picocli)
    functionalTestImplementation(libs.spring.boot.starter.test)
    functionalTestImplementation(libs.spring.boot.starter.webflux)
    functionalTestImplementation(libs.spring.cloud.stream)
    functionalTestImplementation(libs.spring.cloud.stream.test.binder)
    functionalTestImplementation(libs.spring.graphql.test)
    functionalTestImplementation(platform(libs.spring.cloud.dependencies))
    functionalTestRuntimeOnly("dev.daymor.ultimanexus.jvm:configuration-spring-messaging:${project.version}")
    functionalTestRuntimeOnly(libs.testcontainers.postgresql)
    functionalTestRuntimeOnly(libs.testcontainers.r2dbc)

    integrationTestImplementation("dev.daymor.ultimanexus.jvm:starter-spring-reactive-test:${project.version}")

    testRuntimeOnly("dev.daymor.ultimanexus.jvm:starter-spring-reactive-test:${project.version}")
}

val verifyReactiveRuntimeClasspath by
    tasks.registering {
        group = "verification"
        description =
            "Fails if Spring MVC, an embedded servlet container or the Servlet API is on the runtimeClasspath."
        val servletModules =
            Regex(
                "spring-webmvc|spring-boot-starter-web|spring-boot-starter-tomcat|spring-boot-tomcat|tomcat-embed-core|tomcat-embed-websocket|jakarta\\.servlet-api"
            )
        val offenders =
            configurations.named("runtimeClasspath").flatMap { configuration ->
                provider {
                    configuration.incoming.resolutionResult.allComponents
                        .mapNotNull { it.moduleVersion }
                        .filter { servletModules.matches(it.name) }
                        .map { "${it.group}:${it.name}:${it.version}" }
                        .sorted()
                }
            }
        doLast {
            check(offenders.get().isEmpty()) {
                "Servlet-stack artifacts on the reactive runtimeClasspath:\n" +
                    offenders.get().joinToString("\n") { "  $it" }
            }
        }
    }

tasks.named("check") { dependsOn(verifyReactiveRuntimeClasspath) }

tasks.named<JavaCompile>("compileJava") {
    options.compilerArgs.add("-Aultimanexus.migration.frameworkTables=transition-history,feature-flags")
    options.compilerArgs.add(
        "-Aultimanexus.application.class=dev.daymor.ultimanexus.jvm.example.spring.reactive.ReactiveExampleApplication"
    )
}

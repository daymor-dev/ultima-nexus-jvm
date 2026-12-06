plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description =
    "Ultima Nexus JVM Reactive Action Example - Focused WebFlux + R2DBC app showing business actions of every shape " +
        "and a bulk action fired on a schedule: the reactive peer of the blocking action and schedule examples."

extra["featuresCovered"] =
    listOf(
        "GenerateStack",
        "GenerateDto",
        "GenerateTests",
        "PersistR2dbc",
        "ExposeReactiveRest",
        "Queryable",
        "Action",
        "Schedule",
        "Expires",
        "PurgeChildless",
    )

dependencies {
    implementation("dev.daymor.ultimanexus.jvm:application-contract-schedule:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:reactor-flow:${project.version}")
    implementation(libs.reactor.core)
    compileOnly("dev.daymor.ultimanexus.jvm:starter-spring-reactive-test:${project.version}")
    runtimeOnly("dev.daymor.ultimanexus.jvm:starter-spring-migrations-flyway:${project.version}")
    runtimeOnly(libs.postgresql)
    runtimeOnly(libs.r2dbc.postgresql)

    functionalTestImplementation(libs.assertj.core)
    functionalTestImplementation(libs.awaitility)
    functionalTestImplementation(libs.spring.r2dbc)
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

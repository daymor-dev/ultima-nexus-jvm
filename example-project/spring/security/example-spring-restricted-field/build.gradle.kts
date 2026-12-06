plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description =
    "Ultima Nexus JVM Restricted-Field Example - Focused annotation-driven app showing @RestrictedField per-field " +
        "access control over REST, the command line and broker messages."

extra["featuresCovered"] =
    listOf(
        "GenerateStack",
        "GenerateDto",
        "GenerateTests",
        "Queryable",
        "Secured",
        "RestrictedField",
        "Bulk",
        "ExposeRest",
        "ExposeCli",
        "ExposeMessaging",
        "Export",
        "OwnedBy",
    )

dependencies {
    implementation("dev.daymor.ultimanexus.jvm:cli:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:configuration-spring-cli:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:export-csv:${project.version}")
    implementation(libs.spring.cloud.stream)
    implementation(platform(libs.spring.cloud.dependencies))
    runtimeOnly("dev.daymor.ultimanexus.jvm:configuration-spring-messaging:${project.version}")

    functionalTestImplementation("dev.daymor.ultimanexus.jvm:application-contract-event:${project.version}")
    functionalTestImplementation("dev.daymor.ultimanexus.jvm:application-exception:${project.version}")
    functionalTestImplementation("dev.daymor.ultimanexus.jvm:event-consumer-messaging:${project.version}")
    functionalTestImplementation(libs.assertj.core)
    functionalTestImplementation(libs.awaitility)
    functionalTestImplementation(libs.picocli)
    functionalTestImplementation(libs.spring.cloud.stream.test.binder)
    functionalTestImplementation(libs.spring.jdbc)
    functionalTestImplementation(libs.spring.messaging)
}

dependencyAnalysis {
    issues {
        onUnusedDependencies {
            exclude("org.springframework.cloud:spring-cloud-stream")
        }
    }
}

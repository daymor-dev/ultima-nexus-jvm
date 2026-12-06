plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
    alias(libs.plugins.ultimanexus.jvm.bundle.frontend.vaadin)
    alias(libs.plugins.ultimanexus.jvm.bundle.frontend.htmx)
}

description = "Ultima Nexus JVM Annotation Example - Single-file CRUD application " + "using @GenerateApplication."

extra["featuresCovered"] =
    listOf(
        "BusinessKey",
        "GenerateEntity",
        "GenerateStack",
        "GenerateApplication",
        "GenerateDto",
        "GenerateTests",
        "GenerateFrontend",
        "Queryable",
        "Patch",
        "Bulk",
        "Action",
        "Secured",
        "Masked",
        "Cached",
        "RateLimit",
        "Observed",
        "Logged",
        "ApiMeta",
        "ApiInfo",
        "ApiSecurity",
        "DtoNaming",
        "DtoField",
        "Filter",
        "Id",
        "CompositeKey",
        "Persistence",
        "Schema",
        "Indexed",
        "Check",
        "JsonColumn",
        "InSecondaryTable",
    )

dependencies {
    implementation(projects.springCrypto)
    implementation("dev.daymor.ultimanexus.jvm:starter-spring-api-openapi:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:starter-spring-api-rate-limit:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:starter-spring-cache-caffeine:${project.version}")
    implementation(libs.spring.boot.starter.actuator)
    compileOnly(libs.hypersistence.utils)
    compileOnly(libs.vaadin.browserless.test.spring)
    runtimeOnly("dev.daymor.ultimanexus.jvm:starter-spring-migrations-flyway:${project.version}")
    runtimeOnly(libs.hypersistence.utils)

    functionalTestImplementation(libs.assertj.core)
    functionalTestImplementation(libs.micrometer.observation.test)
    functionalTestImplementation(libs.spring.context)
    functionalTestRuntimeOnly(libs.aspectjweaver)
    functionalTestRuntimeOnly(libs.micrometer.observation)
    functionalTestRuntimeOnly(libs.vaadin.browserless.test.spring)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
}

dependencyAnalysis {
    issues {
        onUnusedDependencies {
            exclude("org.springframework.boot:spring-boot-starter-actuator")
            exclude("io.micrometer:micrometer-observation-test")
        }
    }
}

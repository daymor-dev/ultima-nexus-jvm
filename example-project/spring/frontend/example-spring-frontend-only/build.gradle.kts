plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.frontend.vaadin)
    alias(libs.plugins.ultimanexus.jvm.bundle.frontend.htmx)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description =
    "Ultima Nexus JVM Frontend-Only Example - A standalone frontend deployable (the multi-repo topology): " +
        "entities carrying @GenerateClient + @GenerateFrontend(dataAccess = CLIENT) but no @GenerateStack, so the app " +
        "generates its typed client and Vaadin/htmx views and reaches a remote backend over the client, with no " +
        "backend of its own."

extra["featuresCovered"] =
    listOf("GenerateClient", "GenerateFrontend", "GenerateTests", "History", "StoreFile", "ImageRenditions")

dependencies {
    implementation("dev.daymor.ultimanexus.jvm:application-contract-client:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:application-contract-file:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:application-contract-filter:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:application-tostring:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:configuration-spring-client:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:domain-identifiable:${project.version}")
    implementation(libs.jakarta.validation.api)
    implementation(libs.spring.boot)
    implementation(libs.spring.boot.autoconfigure)
    implementation(libs.spring.context)
    implementation(libs.vaadin.flow.server)
    implementation(libs.vaadin.spring.boot.starter)

    functionalTestImplementation(libs.assertj.core)
    functionalTestImplementation(libs.spring.beans)
    functionalTestImplementation(libs.spring.boot.resttestclient)
    functionalTestImplementation(libs.spring.boot.test)
    functionalTestImplementation(libs.spring.context)
    functionalTestImplementation(libs.spring.test)
    functionalTestImplementation(libs.spring.web)
    functionalTestImplementation(libs.vaadin.flow.server)
    functionalTestRuntimeOnly(libs.vaadin.browserless.test.spring)
}

dependencyAnalysis {
    issues {
        onUnusedDependencies {
            exclude("org.springframework:spring-web")
            exclude("io.swagger.core.v3:swagger-annotations-jakarta")
        }
    }
}

plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.frontend.vaadin)
    alias(libs.plugins.ultimanexus.jvm.bundle.frontend.htmx)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description =
    "Ultima Nexus JVM Frontend Group Example - Cross-feature app composing @GenerateFrontend, " +
        "@GenerateClient, and @GeneratePage: an entity-backed UI with a typed client next to a declared page."

extra["featuresCovered"] =
    listOf("GenerateStack", "GenerateFrontend", "GenerateClient", "GeneratePage", "GenerateTests")

dependencies {
    implementation("dev.daymor.ultimanexus.jvm:application-contract-client:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:configuration-spring-client:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:configuration-spring-frontend:${project.version}")
    implementation(libs.vaadin.flow.server)
    implementation(libs.vaadin.spring.boot.starter)
    compileOnly(libs.vaadin.browserless.test.spring)

    functionalTestImplementation("dev.daymor.ultimanexus.jvm:client-transport-rest:${project.version}")
    functionalTestImplementation(libs.assertj.core)
    functionalTestImplementation(libs.spring.beans)
    functionalTestImplementation(libs.spring.boot.test)
    functionalTestImplementation(libs.spring.context)
    functionalTestImplementation(libs.spring.test)
    functionalTestImplementation(libs.spring.web)
    functionalTestRuntimeOnly(libs.vaadin.browserless.test.spring)
}

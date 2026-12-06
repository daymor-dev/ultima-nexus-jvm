plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.frontend.vaadin)
    alias(libs.plugins.ultimanexus.jvm.bundle.frontend.htmx)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description =
    "Ultima Nexus JVM Page Example - Focused annotation-driven app showing @GeneratePage " +
        "(a declared, entity-free frontend page) in isolation."

extra["featuresCovered"] = listOf("GeneratePage", "GenerateTests")

dependencies {
    implementation("dev.daymor.ultimanexus.jvm:configuration-spring-frontend:${project.version}")
    implementation(libs.vaadin.spring.boot.starter)
    compileOnly(libs.vaadin.browserless.test.spring)
    compileOnly(libs.vaadin.flow.server)

    functionalTestRuntimeOnly(libs.vaadin.browserless.test.spring)
    functionalTestRuntimeOnly(libs.vaadin.flow.server)
}

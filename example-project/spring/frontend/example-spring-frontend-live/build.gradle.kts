plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.frontend.vaadin)
    alias(libs.plugins.ultimanexus.jvm.bundle.frontend.htmx)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description =
    "Ultima Nexus JVM Frontend Example - Focused annotation-driven app showing @GenerateFrontend(live = true) " +
        "(mono-repo: backend + generated live-updating Vaadin/htmx views over @ExposeStream) in isolation."

extra["featuresCovered"] =
    listOf("GenerateStack", "GenerateFrontend", "ExposeStream", "Events", "GenerateTests", "History")

dependencies {
    implementation("dev.daymor.ultimanexus.jvm:configuration-spring-frontend:${project.version}")
    implementation(libs.vaadin.flow.server)
    implementation(libs.vaadin.spring.boot.starter)
    compileOnly(libs.vaadin.browserless.test.spring)

    functionalTestRuntimeOnly(libs.vaadin.browserless.test.spring)
    functionalTestRuntimeOnly(libs.vaadin.flow.server)
}

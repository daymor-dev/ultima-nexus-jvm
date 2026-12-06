plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description =
    "Ultima Nexus JVM Frontend Filters Example - Focused annotation-driven app showing @ListView(filterable): " +
        "the generated Vaadin and htmx lists offer a counted filter control over an enum and a to-many relationship."

extra["featuresCovered"] =
    listOf("GenerateStack", "GenerateFrontend", "GenerateTests", "ListView", "UiField", "Queryable", "Filter")

dependencies {
    implementation("dev.daymor.ultimanexus.jvm:configuration-spring-frontend:${project.version}")
    implementation(libs.vaadin.flow.server)
    implementation(libs.vaadin.spring.boot.starter)
    compileOnly(libs.vaadin.browserless.test.spring)

    functionalTestImplementation(libs.assertj.core)
    functionalTestRuntimeOnly(libs.vaadin.browserless.test.spring)
    functionalTestRuntimeOnly(libs.vaadin.flow.server)
}

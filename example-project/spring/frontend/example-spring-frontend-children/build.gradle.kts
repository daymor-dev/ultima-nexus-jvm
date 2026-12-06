plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description =
    "Ultima Nexus JVM Frontend Children Example - Focused annotation-driven app showing the generated " +
        "ordered-children editor: the Vaadin form and the htmx edit page of a checklist add, edit, reorder and " +
        "remove its items in place, in one transaction, through the item's own service."

extra["featuresCovered"] =
    listOf(
        "GenerateStack",
        "GenerateFrontend",
        "GenerateDto",
        "Queryable",
        "Relationship",
        "ChildrenEditor",
        "ListView",
    )

dependencies {
    implementation("dev.daymor.ultimanexus.jvm:configuration-spring-frontend:${project.version}")
    implementation(libs.vaadin.flow.server)
    implementation(libs.vaadin.spring.boot.starter)
    compileOnly(libs.vaadin.browserless.test.spring)

    functionalTestImplementation(libs.assertj.core)
    functionalTestRuntimeOnly(libs.vaadin.browserless.test.spring)
    functionalTestRuntimeOnly(libs.vaadin.flow.server)
}

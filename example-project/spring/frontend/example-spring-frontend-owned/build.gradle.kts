plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description =
    "Ultima Nexus JVM Owned Frontend Example - Focused annotation-driven app showing @GenerateFrontend over an " +
        "@OwnedBy entity: the generated Vaadin/htmx views gate each row's Edit/Delete on its owner and replace the " +
        "owner input with a Just me / Everyone choice for shared-role holders, and show a @RestrictedField only to " +
        "the roles that may write it."

extra["featuresCovered"] =
    listOf(
        "GenerateStack",
        "GenerateFrontend",
        "GenerateTests",
        "GenerateDto",
        "Secured",
        "OwnedBy",
        "RestrictedField",
        "Relationship",
        "UiField",
    )

dependencies {
    implementation("dev.daymor.ultimanexus.jvm:configuration-spring-frontend:${project.version}")
    implementation(libs.vaadin.flow.server)
    implementation(libs.vaadin.spring.boot.starter)
    compileOnly(libs.vaadin.browserless.test.spring)

    functionalTestRuntimeOnly(libs.vaadin.browserless.test.spring)
    functionalTestRuntimeOnly(libs.vaadin.flow.server)
}

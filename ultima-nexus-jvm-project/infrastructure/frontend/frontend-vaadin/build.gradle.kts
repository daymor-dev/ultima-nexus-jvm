plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - Vaadin Flow frontend backend: the reusable base views (AbstractEntityListView " +
        "/ AbstractEntityFormView), the MainLayout navigation shell, the FrontendDataAccessor seam that keeps the " +
        "views agnostic of in-process versus typed-client data access, and the VaadinThemeSupport mapping the neutral " +
        "UiTheme onto the active base theme's custom properties (Lumo or Aura), so a generated Vaadin frontend needs " +
        "only thin per-entity view glue."

dependencies {
    api(projects.applicationContractDiscovery)
    api(projects.applicationContractSaga)
    api(projects.applicationContractSecurity)
    api(projects.applicationContractUi)
    api(libs.vaadin.app.layout.flow)
    api(libs.vaadin.button.flow)
    api(libs.vaadin.flow.html.components)
    api(libs.vaadin.flow.server)
    api(libs.vaadin.ordered.layout.flow)
    api(platform(libs.vaadin.bom))
    implementation(projects.applicationContractEvent)
    implementation(projects.applicationContractFile)
    implementation(projects.applicationContractHistory)
    implementation(projects.applicationException)
    implementation(projects.webException)
    implementation(libs.jsoup)
    implementation(libs.slf4j.api)
    implementation(libs.vaadin.checkbox.flow)
    implementation(libs.vaadin.combo.box.flow)
    implementation(libs.vaadin.dialog.flow)
    implementation(libs.vaadin.flow.components.base)
    implementation(libs.vaadin.flow.data)
    implementation(libs.vaadin.form.layout.flow)
    implementation(libs.vaadin.grid.flow)
    implementation(libs.vaadin.notification.flow)
    implementation(libs.vaadin.radio.button.flow)
    implementation(libs.vaadin.side.nav.flow)
    implementation(libs.vaadin.text.field.flow)
    implementation(libs.vaadin.upload.flow)
    compileOnly(libs.jakarta.servlet.api)

    integrationTestImplementation(projects.annotationJvm)
    integrationTestImplementation(projects.applicationException)
    integrationTestImplementation(libs.assertj.core)
    integrationTestImplementation(libs.vaadin.browserless.test.junit6)
    integrationTestImplementation(libs.vaadin.browserless.test.shared)
    integrationTestImplementation(libs.vaadin.flow.server)
    integrationTestImplementation(libs.vaadin.spring.boot.starter)
    integrationTestImplementation(platform(libs.vaadin.bom))

    testImplementation(libs.assertj.core)
    testImplementation(libs.jspecify)
    testRuntimeOnly(libs.jakarta.servlet.api)
    testRuntimeOnly(libs.junit.jupiter.engine)
}

dependencyAnalysis {
    issues {
        onRuntimeOnly {
            exclude("com.vaadin:vaadin-spring-boot-starter")
        }
        onUnusedDependencies { exclude("com.vaadin:vaadin-spring-boot-starter") }
    }
}

plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.configuration.processor)
}

description =
    "Ultima Nexus JVM Auto-Configuration - Binds the ultima-nexus.frontend.* theme and backend selection and exposes " +
        "the resolved UiTheme bean for the generated Vaadin and htmx views, so a monorepo application themes its " +
        "generated frontend with no code while a custom UiTheme bean takes over, plus the UiViewerSource that tells " +
        "the generated views who is looking, read from the security context."

dependencies {
    api(projects.applicationContractDiscovery)
    api(projects.applicationContractSecurity)
    api(projects.applicationContractUi)
    api(libs.spring.beans)
    api(libs.spring.boot)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.context)
    api(libs.spring.core)
    compileOnly(projects.configurationSpringSecurityFilterChain)
    compileOnly(projects.frontendHtmx)
    compileOnly(projects.frontendVaadin)
    compileOnly(libs.jakarta.servlet.api)
    compileOnly(libs.spring.security.config)
    compileOnly(libs.spring.security.web)
    compileOnly(libs.thymeleaf.spring6)
    compileOnly(libs.vaadin.flow.server)
    compileOnly(libs.vaadin.spring)
    compileOnly(platform(libs.vaadin.bom))

    testImplementation(projects.configurationSpringSecurityFilterChain)
    testImplementation(projects.frontendHtmx)
    testImplementation(projects.frontendVaadin)
    testImplementation(libs.assertj.core)
    testImplementation(libs.jakarta.servlet.api)
    testImplementation(libs.spring.boot.test)
    testImplementation(libs.spring.security.web)
    testImplementation(libs.spring.test)
    testImplementation(libs.spring.web)
    testImplementation(platform(libs.vaadin.bom))
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.thymeleaf.spring6)
}

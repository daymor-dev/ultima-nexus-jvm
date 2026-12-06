plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - htmx + Thymeleaf frontend backend: the HtmxViewSupport that builds the model " +
        "for the shared list and form fragments, the HtmxColumn / HtmxField descriptors, the neutral-theme-to-CSS " +
        "mapping and the HtmxThemeController that serves the resolved theme, the shared native-fragment layout with " +
        "named slots, and the structural stylesheet, so a generated htmx frontend needs only a thin per-entity " +
        "controller. Server-rendered pages within the backend's ceiling; richer views use Vaadin."

dependencies {
    api(projects.applicationContractDiscovery)
    api(projects.applicationContractSaga)
    api(projects.applicationContractSecurity)
    api(projects.applicationContractUi)
    api(libs.jakarta.servlet.api)
    api(libs.spring.context)
    api(libs.spring.core)
    api(libs.spring.web)
    api(libs.spring.webmvc)
    implementation(projects.applicationContractEvent)
    implementation(projects.applicationContractHistory)
    implementation(projects.applicationException)
    implementation(projects.webException)
    implementation(libs.slf4j.api)
    runtimeOnly(libs.webjars.locator.lite)

    testImplementation(projects.annotationJvm)
    testImplementation(libs.assertj.core)
    testImplementation(libs.spring.test)
    testImplementation(libs.thymeleaf)
    testRuntimeOnly(libs.junit.jupiter.engine)
}

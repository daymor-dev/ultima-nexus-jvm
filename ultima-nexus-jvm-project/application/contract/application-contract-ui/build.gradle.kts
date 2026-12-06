plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    api(projects.applicationContractFile)
    api(projects.applicationContractHistory)
    implementation(projects.applicationContractClient)
    implementation(projects.applicationException)

    testImplementation(libs.assertj.core)
}

description =
    "Ultima Nexus JVM Application - Frontend UI contracts: the vendor-neutral, page-oriented UI model (UiApp / UiPage " +
        "/ UiView / UiField / UiAction / UiNavigation) plus the UiDataBinding data-source seam and the UiTheme token " +
        "vocabulary that let a generated frontend render on any JVM backend (Vaadin Flow, htmx + Thymeleaf, ...) with " +
        "no Vaadin, htmx, or Spring type in the neutral model. Frontend-logic and UI/UX are kept as separate layers."

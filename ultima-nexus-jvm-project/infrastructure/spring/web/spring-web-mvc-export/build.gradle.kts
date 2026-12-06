plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.report)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Spring MVC - Controller seam for on-demand export endpoints (GET /export.<format>), streaming " +
        "the rows that match the list query through the selected ExportPort straight to the response."

dependencies {
    api(projects.annotationJvm)
    api(projects.applicationContractPagination)
    api(projects.applicationPortOutputExport)
    api(libs.spring.web)
    api(libs.spring.webmvc)
    implementation(projects.domainIdentifiable)

    testImplementation(projects.applicationPortOutputPagination)
    testImplementation(libs.assertj.core)
}

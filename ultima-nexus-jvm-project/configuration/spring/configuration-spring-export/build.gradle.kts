plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Auto-Configuration - Export backends: registers each ExportPort renderer that is on the " +
        "classpath as a bean, so the generated export controller can select one by format and an application ships " +
        "only the document libraries for the formats it offers."

dependencies {
    api(libs.spring.boot.autoconfigure)
    implementation(projects.applicationContractSecurity)
    implementation(projects.applicationPortOutputExport)
    implementation(libs.spring.beans)
    implementation(libs.spring.context)
    implementation(libs.spring.core)
    compileOnly(projects.exportCsv)
    compileOnly(projects.exportExcel)
    compileOnly(projects.exportPdf)
    runtimeOnly(libs.spring.boot)

    testImplementation(projects.annotationJvm)
    testImplementation(projects.exportCsv)
    testImplementation(libs.assertj.core)
    testImplementation(libs.spring.boot)
    testImplementation(libs.spring.boot.test)
}

plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - PDF export backend: the PdfExportPort that fulfils the vendor-neutral " +
        "ExportPort by rendering the rows as a paginated table with a repeating header row, so a printed export " +
        "stays readable across page breaks."

dependencies {
    api(projects.annotationJvm)
    api(projects.applicationPortOutputExport)
    implementation(libs.openpdf)

    testImplementation(libs.assertj.core)
    testRuntimeOnly(libs.junit.jupiter.engine)
}

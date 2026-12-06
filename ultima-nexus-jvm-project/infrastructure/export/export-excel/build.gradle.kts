plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - Excel export backend: the ExcelExportPort that fulfils the vendor-neutral " +
        "ExportPort by streaming an .xlsx workbook through Apache POI's SXSSF windowed writer, so memory stays " +
        "bounded by the row window rather than by the size of the export."

dependencies {
    api(projects.annotationJvm)
    api(projects.applicationPortOutputExport)
    implementation(libs.poi)
    implementation(libs.poi.ooxml)

    testImplementation(libs.assertj.core)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.poi)
}

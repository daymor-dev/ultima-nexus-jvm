plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - CSV export backend: the CsvExportPort that fulfils the vendor-neutral " +
        "ExportPort by writing RFC 4180 delimiter-separated text straight to the caller's stream, one row at a " +
        "time, with no third-party CSV dependency."

dependencies {
    api(projects.annotationJvm)
    api(projects.applicationPortOutputExport)

    testImplementation(libs.assertj.core)
    testRuntimeOnly(libs.junit.jupiter.engine)
}

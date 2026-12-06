plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - Stored-file reconciliation: the FileReconciler that compares what a file " +
        "store holds (through the FileInventoryPort of any backend) with what the generated @StoreFile tables " +
        "record, lists the stored files no row refers to and the rows whose file is missing, and with an explicit " +
        "request removes the orphans older than a grace period. Dry-run by default; ships the 'files reconcile' " +
        "command-line command and the JDBC and R2DBC readers of the file tables."

dependencies {
    api(projects.applicationContractFile)
    api(projects.applicationContractTenancy)
    api(libs.picocli)
    compileOnly(libs.r2dbc.spi)
    compileOnly(libs.reactor.core)
    compileOnly(libs.spring.jdbc)
    compileOnly(libs.spring.r2dbc)

    testImplementation(libs.assertj.core)
    testImplementation(libs.jackson.databind)
    testImplementation(libs.r2dbc.h2)
    testImplementation(libs.r2dbc.spi)
    testImplementation(libs.reactive.streams)
    testImplementation(libs.reactor.core)
    testImplementation(libs.spring.jdbc)
    testImplementation(libs.spring.r2dbc)
    testRuntimeOnly(libs.h2)
    testRuntimeOnly(libs.junit.jupiter.engine)
}

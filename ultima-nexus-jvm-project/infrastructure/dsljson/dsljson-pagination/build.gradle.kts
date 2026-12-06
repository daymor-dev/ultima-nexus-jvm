plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.report)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM DSL-JSON Pagination - registers writers for framework Page/CursorPage types " +
        "so DSL-JSON can serialise generic record-based pagination responses without relying on its runtime analyser."

dependencies {
    api(projects.dsljsonSerializer)
    api(libs.dsl.json)
    implementation(projects.applicationContractPagination)
}

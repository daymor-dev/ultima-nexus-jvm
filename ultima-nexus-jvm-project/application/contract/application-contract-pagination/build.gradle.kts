plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    api(projects.applicationContractReadable)

    testImplementation(libs.assertj.core)
}

description =
    "Ultima Nexus JVM Application - Pagination contracts: PageRequest, Page, CursoredPage, Sort, Order, Direction, Pageable, FindAllQuery, CursorEncoder."

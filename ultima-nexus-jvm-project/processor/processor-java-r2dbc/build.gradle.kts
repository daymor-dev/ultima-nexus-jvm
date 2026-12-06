plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.report)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Processor R2DBC - Plain-POJO entity emission for the reactive R2DBC persistence backend, " +
        "carrying Spring Data R2DBC @Table / @Id / @Column mapping annotations so R2dbcEntityTemplate maps the table " +
        "without an ORM, keeping reactive entity generation fully separate from the JPA processor."

dependencies {
    api(projects.processorJavaCommon)
    api(libs.javapoet)

    testImplementation(libs.archunit)
    testImplementation(libs.assertj.core)
}

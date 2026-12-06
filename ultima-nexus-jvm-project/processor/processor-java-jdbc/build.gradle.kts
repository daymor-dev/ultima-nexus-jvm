plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.report)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Processor JDBC - Plain-POJO entity emission for the blocking Spring Data JDBC persistence " +
        "backend, carrying Spring Data relational @Table / @Id / @Column mapping annotations so " +
        "JdbcAggregateTemplate maps the table without an ORM, keeping JDBC entity generation fully separate from " +
        "the JPA processor."

dependencies {
    api(projects.processorJavaCommon)
    api(libs.javapoet)

    testImplementation(libs.archunit)
    testImplementation(libs.assertj.core)
}

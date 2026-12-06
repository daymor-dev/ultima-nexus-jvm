plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    api(projects.applicationContractPrivacy)
    api(libs.spring.beans)
    api(libs.spring.core)
    api(libs.spring.jdbc)
    api(libs.spring.tx)
    implementation(libs.spring.boot.jdbc)
    implementation(libs.spring.boot.sql)
    compileOnly(libs.spotbugs.annotations)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testRuntimeOnly(libs.junit.jupiter.engine)
}

description =
    "Ultima Nexus JVM Infrastructure - Relational data-privacy store: the JdbcSubjectKeyStore holding one " +
        "encryption key per data subject and destroying it to make a crypto-shred irreversible, the " +
        "JdbcSubjectTrailErasure clearing a subject's recorded audit values while keeping the trail's shape, and " +
        "the initializer provisioning both tables at startup over the application's data source."

plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - R2DBC reactive data-privacy store: the R2dbcSubjectKeyStore holding one " +
        "encryption key per data subject over a reactive DatabaseClient and destroying it to make a crypto-shred " +
        "irreversible, and the R2dbcSubjectTrailErasure clearing a subject's recorded audit values without blocking " +
        "the event loop."

dependencies {
    api(projects.annotationJvm)
    api(projects.applicationContractPrivacy)
    api(libs.reactor.core)
    api(libs.spring.r2dbc)
    api(libs.spring.tx)
    implementation(projects.reactorFlow)
    implementation(libs.r2dbc.spi)
    implementation(libs.reactive.streams)
    compileOnly(libs.spotbugs.annotations)

    testImplementation(projects.applicationException)
    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.reactor.test)
    testRuntimeOnly(libs.junit.jupiter.engine)
}

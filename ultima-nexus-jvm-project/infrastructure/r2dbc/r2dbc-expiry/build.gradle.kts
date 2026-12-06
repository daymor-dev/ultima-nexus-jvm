plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - Reactive expiry purge: the R2dbcExpiryPurger that deletes the expired rows of " +
        "an @Expires entity in bounded, keyed batches over a Spring DatabaseClient and answers the run as a " +
        "publisher, so a reactive application purges without holding a thread."

dependencies {
    api(projects.applicationContractSchedule)
    api(libs.reactor.core)
    api(libs.spring.r2dbc)
    implementation(projects.reactorFlow)
    implementation(libs.r2dbc.spi)
    implementation(libs.reactive.streams)
    implementation(libs.slf4j.api)

    testImplementation(libs.assertj.core)
    testImplementation(libs.r2dbc.h2)
    testImplementation(libs.reactor.test)
}

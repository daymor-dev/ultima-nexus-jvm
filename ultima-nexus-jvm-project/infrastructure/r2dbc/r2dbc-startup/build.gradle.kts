plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.configuration.processor)
}

description =
    "Ultima Nexus JVM Infrastructure - Bounded R2DBC startup: the StartupBlocking helper every reactive schema " +
        "initializer waits through, so a database that never answers fails startup after ultima-nexus.startup.timeout " +
        "with a message naming what was being initialised, the database and the property to raise, instead of " +
        "hanging the application; and the low-precedence connection-pool defaults that bound how long a request " +
        "waits for a connection and how long a new connection may take to open."

dependencies {
    api(libs.r2dbc.spi)
    api(libs.reactor.core)
    api(libs.spring.boot)
    api(libs.spring.core)
    implementation(libs.spring.r2dbc)
    runtimeOnly(libs.micrometer.observation)

    testImplementation(libs.assertj.core)
    testImplementation(libs.spring.test)
    testRuntimeOnly(libs.junit.jupiter.engine)
}

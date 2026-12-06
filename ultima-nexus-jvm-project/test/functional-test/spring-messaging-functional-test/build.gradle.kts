plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Test - Messaging-transport functional test support " +
        "(a Spring Cloud Stream TestChannelBinder harness plus the inbound write / patch / restore " +
        "assertion suites for message-driven entities that publish no HTTP controller, plus the relay suites " +
        "and published-event recorder for store-free entities that relay each command as an event)."

dependencies {
    api(projects.adapterSerializer)
    api(projects.applicationContractEvent)
    api(projects.springEventsFunctionalTest)
    api(libs.junit.jupiter.api)
    api(libs.spring.beans)
    api(libs.spring.boot.test)
    api(libs.spring.cloud.stream.test.binder)
    api(libs.spring.context)
    api(libs.spring.jdbc)
    api(libs.spring.messaging)
    api(libs.spring.r2dbc)
    api(platform(libs.spring.cloud.dependencies))
    implementation(projects.domainIdentifiable)
    implementation(libs.assertj.core)
    implementation(libs.awaitility)
    implementation(libs.reactor.core)
    implementation(libs.spring.core)
    implementation(libs.spring.tx)
    compileOnly(libs.jspecify)
    runtimeOnly("net.java.dev.jna:jna:5.18.1")
    runtimeOnly("org.testcontainers:testcontainers-jdbc:2.0.5")
    runtimeOnly(libs.hibernate.core)
    runtimeOnly(libs.testcontainers)
    runtimeOnly(libs.testcontainers.postgresql)
}

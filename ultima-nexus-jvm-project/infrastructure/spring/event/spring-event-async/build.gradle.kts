plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - Asynchronous domain-event delivery runtime: the @OnEntityEvent consumer " +
        "meta-annotation (composing @Async(\"ultimaNexusEventExecutor\") + @TransactionalEventListener) and the " +
        "EventMdcTaskDecorator that propagates the request thread's SLF4J MDC onto the event executor thread so an " +
        "off-thread listener keeps the originating correlation, user, and tenant context."

dependencies {
    api(libs.spring.context)
    api(libs.spring.core)
    api(libs.spring.tx)
    implementation(libs.slf4j.api)

    testImplementation(libs.assertj.core)
    testImplementation(libs.junit.jupiter.api)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.logback.classic)
}

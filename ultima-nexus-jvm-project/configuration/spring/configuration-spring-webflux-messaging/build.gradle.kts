plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Auto-Configuration - Reactive message-driven output: registers the default in-process " +
        "ReactiveEventPublisherPort so a generated reactive messaging output adapter (a database-free reactive " +
        "producer) has a non-blocking publisher to inject. Backs off when the application supplies its own reactive " +
        "publisher."

dependencies {
    api(projects.applicationContractEvent)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.context)
    implementation(projects.springWebfluxMessaging)
    runtimeOnly(libs.spring.boot)
    runtimeOnly(libs.spring.core)

    testImplementation(libs.assertj.core)
    testImplementation(libs.spring.boot.test)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.logback.classic)
}

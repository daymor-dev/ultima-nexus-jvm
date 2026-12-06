plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - R2DBC reactive managed-webhook store: the R2dbcWebhookSubscriptionStore " +
        "holding the endpoints consumers registered, the R2dbcWebhookDeliveryStore recording what is owed and " +
        "claiming due rows with SKIP LOCKED, the reactive pipeline and dispatcher fanning one event out to many " +
        "endpoints concurrently without holding a thread per subscriber, the bridge offering each committed domain " +
        "event to that pipeline, and the initializer provisioning both tables over the reactive connection factory."

dependencies {
    api(projects.applicationContractEvent)
    api(projects.applicationContractWebhook)
    api(projects.r2dbcStartup)
    api(projects.springWebhook)
    "integrationTestImplementation"(libs.assertj.core)
    "integrationTestImplementation"(libs.testcontainers.postgresql)
    "integrationTestRuntimeOnly"(libs.r2dbc.postgresql)
    "integrationTestRuntimeOnly"(libs.testcontainers)
    api(libs.r2dbc.spi)
    api(libs.reactor.core)
    api(libs.spring.beans)
    api(libs.spring.r2dbc)
    api(libs.spring.tx)
    api(libs.spring.webflux)
    implementation(projects.reactorFlow)
    implementation(libs.reactive.streams)
    implementation(libs.spring.web)
    compileOnly(libs.spotbugs.annotations)

    testImplementation(libs.assertj.core)
    testImplementation(libs.jackson3.databind)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
    testImplementation(libs.reactor.test)
    testRuntimeOnly(libs.junit.jupiter.engine)
}

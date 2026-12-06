plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    api(projects.applicationContractEvent)
    api(projects.applicationContractWebhook)
    api(libs.jackson3.databind)
    api(libs.spring.context)
    api(libs.spring.core)
    api(libs.spring.web)
    implementation(projects.domainIdentifiable)
    implementation(libs.jackson3.core)
    implementation(libs.slf4j.api)
    compileOnly(libs.spotbugs.annotations)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
    testImplementation(libs.spring.test)
    testCompileOnly(libs.hamcrest)
    testRuntimeOnly(libs.junit.jupiter.engine)
}

description =
    "Ultima Nexus JVM Infrastructure - Managed-webhook delivery: the WebhookEventTranslator turning a domain event " +
        "of an entity declared subscribable into the webhook event its subscribers receive, the WebhookEventBridge " +
        "offering it to the WebhookDeliveryPipeline, which records what each event is owed to and drains it with " +
        "exponential backoff before dead-lettering an endpoint that stays broken, the HttpWebhookDispatcher signing " +
        "one attempt per the Standard Webhooks specification and POSTing it through a customizable RestClient, and " +
        "the one schema script every store backend provisions its tables from."

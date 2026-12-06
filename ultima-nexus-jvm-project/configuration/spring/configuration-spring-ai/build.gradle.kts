plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.configuration.processor)
}

description =
    "Ultima Nexus JVM Auto-Configuration - Registers the AI runtime from ultima-nexus.ai.*: the ChatClient-backed " +
        "completion / structured ports, the EmbeddingModel-backed embedding port, and the VectorStore-backed vector " +
        "store port, each conditional on the Spring AI bean being present and on the absence of an " +
        "application-supplied port so a stub or a different AI backend can take over."

dependencies {
    api(projects.applicationContractAi)
    api(projects.springAiClient)
    api(libs.spring.ai.client.chat)
    api(libs.spring.ai.model)
    api(libs.spring.ai.vector.store)
    api(libs.spring.beans)
    api(libs.spring.boot)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.context)
    api(platform(libs.spring.ai.bom))
    implementation(libs.spring.core)
    runtimeOnly(libs.reactor.core)

    testImplementation(libs.assertj.core)
    testImplementation(libs.spring.ai.commons)
    testImplementation(libs.spring.boot.test)
    testRuntimeOnly(libs.junit.jupiter.engine)
}

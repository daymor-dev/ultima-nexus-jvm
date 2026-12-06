plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies { testImplementation(libs.assertj.core) }

description =
    "Ultima Nexus JVM Application - Outbound AI contracts: the AiCompletionPort / AiStructuredPort / EmbeddingPort / " +
        "VectorStorePort seams and the vendor-neutral AiPrompt / VectorDocument / VectorQuery / AiClientException " +
        "carriers that decouple the generated AI output adapter from any concrete AI client."

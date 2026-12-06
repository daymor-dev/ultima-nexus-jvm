plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies { testImplementation(libs.assertj.core) }

description =
    "Ultima Nexus JVM Application - Batch contracts: the source-agnostic BatchJobPort launch seam and the " +
        "vendor-neutral BatchJobRequest / BatchJobResult / BatchJobException carriers that decouple the generated " +
        "batch-trigger endpoints from any concrete batch engine (Spring Batch, ...). A job is launched by name with " +
        "engine-neutral parameters and tracked through the async-job store; where its data comes from or goes to — a " +
        "file, a source database, a message topic, a custom reader — is the job's own concern, not the port's."

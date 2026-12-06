plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

dependencies { implementation(projects.domainIdentifiable) }

description =
    "Ultima Nexus JVM Application - Output port interfaces for body-driven bulk write operations (saveAll, updateAll, patchAll, deleteAllById)."

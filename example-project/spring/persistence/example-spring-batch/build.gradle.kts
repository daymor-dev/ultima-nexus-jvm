plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description =
    "Ultima Nexus JVM Batch Example - Focused annotation-driven app showing @BatchImport + @BatchExport, " +
        "@BatchLoad and a Kafka @BatchDrain."

extra["featuresCovered"] =
    listOf("GenerateStack", "GenerateDto", "GenerateTests", "BatchImport", "BatchExport", "BatchLoad", "BatchDrain")

dependencies {
    implementation("dev.daymor.ultimanexus.jvm:application-contract-batch:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:application-contract-file:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:configuration-spring-batch:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:configuration-spring-file:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:spring-batch-file:${project.version}")
    implementation(libs.spring.batch.core)
    implementation(libs.spring.batch.infrastructure)
    implementation(libs.spring.boot.batch)
    implementation(libs.spring.boot.kafka)
    implementation(libs.spring.kafka)
    runtimeOnly("dev.daymor.ultimanexus.jvm:file-storage-local:${project.version}")
}

dependencyAnalysis {
    issues {
        onUnusedDependencies {
            exclude("org.springframework.boot:spring-boot-batch")
            exclude("org.springframework.boot:spring-boot-kafka")
            exclude("org.springframework.kafka:spring-kafka")
        }
    }
}

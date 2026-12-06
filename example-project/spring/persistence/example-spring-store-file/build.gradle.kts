plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description =
    "Ultima Nexus JVM Store-File Example - Focused annotation-driven app showing @StoreFile attachments, image " +
        "renditions derived on upload and in the background, and audio renditions encoded in the background."

extra["featuresCovered"] =
    listOf(
        "GenerateStack",
        "GenerateDto",
        "GenerateTests",
        "StoreFile",
        "ImageRenditions",
        "AudioRenditions",
        "Derive",
        "JobHandler",
    )

dependencies {
    implementation("dev.daymor.ultimanexus.jvm:application-contract-file:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:application-contract-job:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:configuration-spring-file:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:file-reconcile:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:file-storage-local:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:starter-spring-api-openapi:${project.version}")
    implementation(libs.spring.context)
    runtimeOnly("dev.daymor.ultimanexus.jvm:configuration-spring-cli:${project.version}")
    runtimeOnly("dev.daymor.ultimanexus.jvm:starter-spring-file-audio-ffmpeg:${project.version}")
    runtimeOnly("dev.daymor.ultimanexus.jvm:starter-spring-file-image-ffmpeg:${project.version}")

    functionalTestImplementation(libs.assertj.core)
    functionalTestImplementation(libs.awaitility)
    functionalTestImplementation(libs.picocli)
    functionalTestImplementation(libs.spring.jdbc)
}

plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description =
    "Ultima Nexus JVM Frontend Example - Focused annotation-driven app showing @GenerateFrontend " +
        "(mono-repo: backend + generated Vaadin/htmx views in one deployable) in isolation."

extra["featuresCovered"] = listOf("GenerateStack", "GenerateFrontend", "GenerateTests", "StoreFile", "ImageRenditions")

dependencies {
    implementation("dev.daymor.ultimanexus.jvm:application-contract-file:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:configuration-spring-file:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:configuration-spring-frontend:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:file-storage-local:${project.version}")
    implementation(libs.vaadin.flow.server)
    implementation(libs.vaadin.spring.boot.starter)
    compileOnly(libs.vaadin.browserless.test.spring)
    runtimeOnly("dev.daymor.ultimanexus.jvm:starter-spring-file-image-ffmpeg:${project.version}")

    functionalTestRuntimeOnly(libs.vaadin.browserless.test.spring)
    functionalTestRuntimeOnly(libs.vaadin.flow.server)
}

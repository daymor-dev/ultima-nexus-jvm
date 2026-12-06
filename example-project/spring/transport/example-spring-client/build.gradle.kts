plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description = "Ultima Nexus JVM Client Example - Focused annotation-driven app showing @GenerateClient in isolation."

extra["featuresCovered"] =
    listOf("GenerateStack", "GenerateTests", "GenerateClient", "GenerateDto", "Secured", "OwnedBy", "RestrictedField")

dependencies {
    implementation("dev.daymor.ultimanexus.jvm:application-contract-client:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:configuration-spring-client:${project.version}")
    runtimeOnly(libs.spring.security.oauth2.jose)
    runtimeOnly(libs.spring.security.oauth2.resource.server)

    functionalTestImplementation("dev.daymor.ultimanexus.jvm:client-transport-rest:${project.version}")
    functionalTestImplementation(libs.assertj.core)
}

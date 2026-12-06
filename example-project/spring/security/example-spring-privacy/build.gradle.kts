plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description =
    "Ultima Nexus JVM Data-Privacy Example - Focused annotation-driven app showing @PersonalData subject access and erasure."

extra["featuresCovered"] =
    listOf("GenerateStack", "GenerateDto", "GenerateTests", "Queryable", "PersistJpa", "PersonalData", "SubjectId")

dependencies {
    implementation("dev.daymor.ultimanexus.jvm:application-contract-privacy:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:application-exception:${project.version}")
    implementation(libs.spring.tx)

    functionalTestImplementation("dev.daymor.ultimanexus.jvm:spring-privacy:${project.version}")
    functionalTestImplementation(libs.assertj.core)
}

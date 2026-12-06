plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Test - Write-side service integration test" +
        " interfaces (save, updateById, patchById, deleteById)."

dependencies {
    api(projects.applicationContractPatch)
    api(projects.domainIdentifiable)
    api(projects.springServiceIntegrationTest)
    api(projects.springServiceWritable)
    api(libs.junit.jupiter.api)
    implementation(projects.applicationException)
    implementation(libs.assertj.core)
    compileOnly(libs.jspecify)
    runtimeOnly(libs.spring.boot)
    runtimeOnly(libs.spring.data.jpa)
}

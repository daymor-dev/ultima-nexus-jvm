plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Test - Write-side functional test interfaces (save, updateById, patchById, " +
        "deleteById, bulk save/update/patch/delete, filtered update/patch/delete)."

dependencies {
    api(projects.springFunctionalTest)
    api(libs.junit.jupiter.api)
    implementation(libs.assertj.core)
    implementation(libs.awaitility)
    implementation(libs.spring.web)
    compileOnly(libs.jspecify)
}

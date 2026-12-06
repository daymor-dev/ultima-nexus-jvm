plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Test - Events functional test support " +
        "(an after-commit @Events recorder stub plus the publish-after-commit assertion suite)."

dependencies {
    api(projects.applicationContractEvent)
    api(projects.springWritableFunctionalTest)
    api(libs.junit.jupiter.api)
    api(libs.spring.boot.test)
    api(libs.spring.context)
    api(libs.spring.tx)
    implementation(projects.springFunctionalTest)
    implementation(libs.spring.web)
    compileOnly(libs.jspecify)
}

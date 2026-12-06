plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    api(projects.applicationContractFeatureflag)
    api(projects.featureflagCore)
    api(libs.jakarta.servlet.api)
    api(libs.spring.webmvc)
    implementation(libs.spring.web)
    compileOnly(libs.spotbugs.annotations)

    testImplementation(projects.applicationContractTenancy)
    testImplementation(libs.assertj.core)
    testImplementation(libs.spring.test)
    testRuntimeOnly(libs.junit.jupiter.engine)
}

description =
    "Ultima Nexus JVM Spring Web MVC Feature Flag - The runtime @FeatureGated marker the code generator stamps on " +
        "a gated controller and the interceptor that evaluates it per request, answering 404 rather than 403 when " +
        "the capability is off so an unreleased feature is never disclosed."

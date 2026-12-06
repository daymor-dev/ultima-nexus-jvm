plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    api(projects.applicationContractFeatureflag)
    api(libs.reactor.core)
    api(libs.spring.web)
    api(libs.spring.webflux)
    implementation(projects.springTenancyReactive)
    compileOnly(libs.spotbugs.annotations)

    testImplementation(libs.assertj.core)
    testImplementation(libs.spring.test)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.spring.context)
}

description =
    "Ultima Nexus JVM Infrastructure - Reactive feature-flag gate: the WebFilter peer of the servlet interceptor, " +
        "resolving the @FeatureGated marker the code generator stamps on a reactive controller and answering 404 " +
        "rather than 403 when the capability is off, without blocking the event loop to reach the decision."

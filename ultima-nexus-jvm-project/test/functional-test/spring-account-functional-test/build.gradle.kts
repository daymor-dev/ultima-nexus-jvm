plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Test - Local account functional test suite: a client for every account route (native and " +
        "browser, with a cookie jar and the fetch-metadata header), a notification port that captures the mailed " +
        "codes, and the standard journeys - registration and confirmation, sign-in, refresh rotation with reuse " +
        "detection and a single winner under concurrency, sign-out everywhere, password reset and change, address " +
        "change with the report link, step-up before deletion, byte-identical answers that reveal nothing, the " +
        "cookie flags and the cross-site refusal, and the per-address rate limit - for an application to run " +
        "against its own configuration."

dependencies {
    api(projects.applicationContractAccount)
    api(projects.applicationContractNotification)
    api(libs.junit.jupiter.api)
    implementation(projects.reactorFlow)
    implementation(projects.springFunctionalTest)
    implementation(projects.webAccount)
    implementation(libs.assertj.core)
    implementation(libs.json.path)
    implementation(libs.reactive.streams)
    implementation(libs.spring.web)
    compileOnly(libs.jspecify)
    compileOnly(libs.reactor.core)

    testImplementation(projects.accountCore)
    testRuntimeOnly(libs.junit.jupiter.engine)
}

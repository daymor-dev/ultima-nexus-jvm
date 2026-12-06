plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.configuration.processor)
}

description =
    "Ultima Nexus JVM Auto-Configuration - Registers the asynchronous operation runtime: an AsyncJobStore " +
        "(in-memory default, Redis when selected by ultima-nexus.async.store), the AsyncOperationDispatcher on " +
        "the managed virtual-thread executor, and the job-status controller, all gated on " +
        "ultima-nexus.async.enabled (default true)."

dependencies {
    api(projects.applicationContractAsync)
    api(projects.applicationContractMetrics)
    api(projects.springWebMvcAsync)
    api(libs.spring.beans)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.context)
    compileOnly(libs.jackson3.databind)
    compileOnly(libs.spring.data.redis)
    runtimeOnly(libs.spring.boot)
    runtimeOnly(libs.spring.core)

    testImplementation(libs.assertj.core)
    testImplementation(libs.spring.boot.test)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.logback.classic)
}

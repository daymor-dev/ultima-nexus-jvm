plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Spring MVC - Runtime support for asynchronous operations. Ships an AsyncJobStore SPI " +
        "(in-memory default plus a Redis backend), an AsyncOperationDispatcher that runs a long-running operation " +
        "on the framework's managed virtual-thread executor while tracking the job, and a job-status " +
        "controller the 202 Accepted response's Location header points at."

dependencies {
    api(projects.applicationContractAsync)
    api(projects.applicationContractMetrics)
    api(libs.spring.context)
    api(libs.spring.web)
    compileOnly(libs.spotbugs.annotations)
    compileOnly(libs.spring.data.redis)
    runtimeOnly(libs.spring.core)

    testImplementation(libs.assertj.core)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.logback.classic)
}

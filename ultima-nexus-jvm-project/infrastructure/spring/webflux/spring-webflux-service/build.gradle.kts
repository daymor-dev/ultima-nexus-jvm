plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Spring WebFlux Service - Reactive transactional service interfaces that extend the reactive " +
        "input ports with non-blocking transaction boundaries, returning java.util.concurrent.Flow.Publisher results."

dependencies {
    api(projects.annotationJvm)
    api(projects.applicationContractBulk)
    api(projects.applicationContractFilter)
    api(projects.applicationContractLink)
    api(projects.applicationContractPagination)
    api(projects.applicationContractPatch)
    api(projects.applicationContractReadable)
    api(projects.applicationContractSecurity)
    api(projects.applicationContractWritable)
    api(projects.applicationPortInputReactive)
    api(projects.applicationPortOutputReactive)
    api(projects.domainIdentifiable)
    api(projects.springSecurityReactive)
    api(libs.reactor.core)
    api(libs.spring.tx)
    implementation(projects.applicationException)
    implementation(projects.reactorFlow)
    implementation(projects.springServiceBulk)
    implementation(libs.reactive.streams)
    compileOnly(libs.spring.security.core)
    runtimeOnly(libs.spring.core)

    testImplementation(testFixtures(projects.domainIdentifiable))
    testImplementation(libs.assertj.core)
    testImplementation(libs.reactor.test)
    testRuntimeOnly(libs.spring.security.core)
}

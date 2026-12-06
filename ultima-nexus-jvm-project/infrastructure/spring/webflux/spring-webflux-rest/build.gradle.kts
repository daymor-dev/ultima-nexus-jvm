plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.report)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Spring WebFlux REST - Reactive controller interfaces returning Mono<ResponseEntity<?>> and " +
        "Flux, bridging the reactive input ports (java.util.concurrent.Flow.Publisher) to Reactor at the web boundary."

dependencies {
    api(projects.annotationJvm)
    api(projects.applicationContractFilter)
    api(projects.applicationContractPagination)
    api(projects.applicationContractPatch)
    api(projects.applicationContractReadable)
    api(projects.applicationContractSecurity)
    api(projects.applicationPortInputProjection)
    api(projects.applicationPortInputReactive)
    api(projects.domainIdentifiable)
    api(projects.springSecurityReactive)
    api(projects.springWebPatch)
    api(libs.reactor.core)
    api(libs.spring.context)
    api(libs.spring.web)
    implementation(projects.applicationContractProjection)
    implementation(projects.applicationContractWritable)
    implementation(projects.applicationException)
    implementation(projects.reactorFlow)
    implementation(projects.springWebAdapter)
    implementation(libs.jakarta.validation.api)
    implementation(libs.reactive.streams)
    implementation(libs.spring.tx)
    compileOnly(libs.spring.security.core)

    testImplementation(projects.applicationPortOutputProjection)
    testImplementation(projects.applicationPortOutputReactive)
    testImplementation(testFixtures(projects.domainIdentifiable))
    testImplementation(libs.assertj.core)
    testImplementation(libs.reactor.test)
}

plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Spring WebFlux Pagination - ReactivePageRequestArgumentResolver binding the framework's " +
        "?page=/?size=/?sort=/?total=/?cursor=/?after=/?before=/?expand= query parameters to a FindAllQuery on WebFlux."

dependencies {
    api(projects.applicationContractPagination)
    api(projects.springWebPagination)
    api(libs.reactor.core)
    api(libs.spring.core)
    api(libs.spring.web)
    api(libs.spring.webflux)

    testImplementation(libs.assertj.core)
    testImplementation(libs.reactive.streams)
    testImplementation(libs.reactor.test)
    testImplementation(libs.spring.test)
    testRuntimeOnly(libs.spring.context)
}

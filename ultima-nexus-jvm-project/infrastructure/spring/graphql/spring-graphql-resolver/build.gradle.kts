plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    api(projects.applicationContractChangefeed)
    api(projects.applicationContractGraphql)
    api(projects.applicationContractPagination)
    api(libs.graphql.java)
    api(libs.reactor.core)
    api(libs.spring.graphql)
    implementation(projects.applicationContractHttp)
    implementation(projects.applicationException)
    implementation(projects.reactorFlow)
    implementation(libs.spring.context)

    testImplementation(libs.assertj.core)
    testRuntimeOnly(libs.junit.jupiter.engine)
}

description =
    "Ultima Nexus JVM Infrastructure - GraphQL resolver support: the ConnectionAssembler that renders a framework " +
        "page as a cursor connection, the GraphQlErrorMapper classifying a framework exception into a neutral " +
        "GraphQlError for both the data-fetcher and subscription seams, and the bridge serving a GraphQL " +
        "subscription from the same change feed the streaming transport uses."

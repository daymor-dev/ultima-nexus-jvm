plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    api(projects.annotationJvm)
    api(projects.applicationContractPagination)
    api(projects.applicationContractReadable)
    implementation(projects.applicationException)

    testImplementation(libs.assertj.core)
}

description =
    "Ultima Nexus JVM Application - Filter contracts: FilterRequest, FilterCriterion, FilterableFieldRegistry (Operator lives in annotation-jvm)."

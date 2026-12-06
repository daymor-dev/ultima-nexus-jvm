plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.report)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Processor Spring Stack - Tier 2 annotation processor generating a complete hexagonal stack."

dependencies {
    api(projects.annotationJvm)
    api(projects.processorJavaCommon)
    api(projects.processorJavaDto)
    api(projects.processorJavaJpa)
    api(projects.processorJavaSpring)
    api(projects.processorSourceModel)
    api(libs.javapoet)
    implementation(projects.processorJavaGraphql)
    implementation(projects.processorJavaGrpc)
    implementation(projects.processorJavaJdbc)
    implementation(projects.processorJavaJooq)
    implementation(projects.processorJavaR2dbc)
    implementation(projects.processorSourceJavac)

    integrationTestRuntimeOnly(projects.applicationContractProjection)
    integrationTestRuntimeOnly(projects.processorJavaHibernate)

    testImplementation(testFixtures(projects.processorJavaCommon))
    testImplementation(libs.archunit)
    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
}

tasks.register("printItClasspath") {
    val cp = sourceSets["integrationTest"].runtimeClasspath
    doLast { println(cp.asPath) }
}

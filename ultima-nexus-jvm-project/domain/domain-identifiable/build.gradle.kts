plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
    alias(libs.plugins.ultimanexus.jvm.test.test.fixtures)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
}

description = "Ultima Nexus JVM Domain - Defines the Identifiable contract for uniquely identified entities."

dependencies {

    testImplementation(testFixtures(projects.domainIdentifiable))
    testImplementation(libs.assertj.core)

    testFixturesCompileOnly(libs.jspecify)
}

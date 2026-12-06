plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description = "Ultima Nexus JVM Test - Vendor-neutral test contracts for input pagination ports."

dependencies {
    api(projects.applicationContractPagination)
    api(projects.applicationPortInputPagination)
    api(libs.junit.jupiter.api)
    implementation(projects.domainIdentifiable)
    implementation(libs.assertj.core)
    compileOnly(libs.jspecify)
}

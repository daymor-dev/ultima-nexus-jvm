plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Test - Outbound AI functional test support " +
        "(a recording AI port stub so a @CallAi write path runs with no model reachable)."

dependencies {
    api(projects.applicationContractAi)
    api(libs.spring.boot.test)
    api(libs.spring.context)
    compileOnly(libs.jspecify)
}

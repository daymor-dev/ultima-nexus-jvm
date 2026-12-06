plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - ShedLock schedule-lock backend: the ShedLockScheduleLockPort that fulfils " +
        "the vendor-neutral ScheduleLockPort, so a clustered schedule fires once across the cluster using whichever " +
        "store the application already runs — a database, a cache, or any other ShedLock provider."

dependencies {
    api(projects.applicationContractSchedule)
    api(libs.shedlock.core)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
    testRuntimeOnly(libs.junit.jupiter.engine)
}

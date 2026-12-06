plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.configuration.processor)
}

description =
    "Ultima Nexus JVM Auto-Configuration - Scheduling auto-config: wires the Spring TaskScheduler backend behind the " +
        "neutral scheduling port and exposes the ultima-nexus.schedule.* properties that let an operator retune a " +
        "declared cadence per environment, plus the optional ShedLock cluster-lock backend that makes a clustered " +
        "schedule fire once across the cluster when a ShedLock LockProvider is present."

dependencies {
    api(projects.applicationContractEvent)
    api(projects.applicationContractSchedule)
    api(libs.spring.beans)
    api(libs.spring.boot)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.boot.sql)
    api(libs.spring.context)
    implementation(projects.springSchedule)
    compileOnly(projects.scheduleLockShedlock)
    compileOnly(libs.shedlock.core)

    testImplementation(projects.scheduleLockShedlock)
    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.shedlock.core)
    testImplementation(libs.spring.boot.test)
}

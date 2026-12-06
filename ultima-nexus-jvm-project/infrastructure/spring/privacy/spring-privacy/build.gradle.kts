plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    api(projects.annotationJvm)
    api(projects.applicationContractPrivacy)
    api(projects.applicationContractSecurity)
    api(libs.spring.beans)
    api(libs.spring.tx)
    compileOnly(libs.spotbugs.annotations)

    testImplementation(projects.applicationException)
    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testRuntimeOnly(libs.junit.jupiter.engine)
}

description =
    "Ultima Nexus JVM Infrastructure - Data-privacy backend-neutral core: the SubjectDataRegistry naming which " +
        "entities hold a subject's data, the AesGcmSubjectCipher whose per-subject key makes a crypto-shred " +
        "irreversible, the SubjectErasureOrchestrator applying a strategy across the reference graph while " +
        "honouring legal holds, and the ErasureReportFactory recording what was erased and what was withheld."

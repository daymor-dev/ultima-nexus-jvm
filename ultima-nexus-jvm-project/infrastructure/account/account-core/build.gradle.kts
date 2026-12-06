plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
    alias(libs.plugins.ultimanexus.jvm.dependency.lombok)
}

dependencies {
    api(projects.applicationContractAccount)
    api(projects.applicationContractNotification)
    api(projects.applicationContractSecurity)
    api(libs.spring.security.oauth2.jose)
    implementation(projects.reactorFlow)
    implementation(libs.caffeine)
    implementation(libs.reactive.streams)
    implementation(libs.reactor.core)
    implementation(libs.spring.security.crypto)
    compileOnly(libs.spotbugs.annotations)
    runtimeOnly(libs.bouncycastle.bcprov)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.nimbus.jose.jwt)
    testImplementation(libs.spring.security.oauth2.core)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testAnnotationProcessor(libs.lombok)
}

description =
    "Ultima Nexus JVM Infrastructure - Local account core: the stack-neutral services of the account module on " +
        "Flow.Publisher. PasswordHashing (Argon2id at the OWASP minimum or above, rehash on sign-in), " +
        "PasswordPolicy, SignInService (per-account exponential backoff, one refusal for every cause, a dummy " +
        "hash generated at start-up), TokenIssuer, RefreshFamilies (rotation, reuse detection, an absolute family " +
        "lifetime), SessionGenerationCheck (the TokenClaimCheck that makes the ver claim revoke), StepUp and the " +
        "bootstrap administrator, and the credential flows: one-time codes (hashed, single use, short lived), " +
        "registration and verification that do not reveal which addresses are registered, password recovery, " +
        "password, username and address changes, account deletion with the application's erasure, the default " +
        "English mail composer and the federated link policy."

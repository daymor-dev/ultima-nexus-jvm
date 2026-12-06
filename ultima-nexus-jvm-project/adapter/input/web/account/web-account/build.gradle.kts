plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    api(projects.accountCore)
    api(projects.applicationContractAccount)
    api(libs.spring.security.oauth2.jose)
    api(libs.spring.web)

    testImplementation(libs.assertj.core)
    testRuntimeOnly(libs.junit.jupiter.engine)
}

description =
    "Ultima Nexus JVM Adapter - Local account web contract shared by the servlet and the reactive stack: the " +
        "request bodies of every account route, the cookie carriers of a browser (an HttpOnly, Secure, " +
        "SameSite=Strict refresh cookie scoped to the account routes), the fetch-metadata decision that tells a " +
        "browser from a native client and refuses a cross-site call, the mapping of every refusal to an RFC 9457 " +
        "problem that does not reveal which accounts exist, the language of a request, the caller an access token " +
        "names and the answers both stacks build the same way."

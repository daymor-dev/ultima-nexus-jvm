plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.starter)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.library)
}

description =
    "Ultima Nexus JVM Starter - Local accounts for the reactive stack. One dependency that gives a WebFlux " +
        "application its own sign-in: the sign-in, refresh, sign-out, registration, address confirmation, password " +
        "recovery and change, username and address change, re-authentication and deletion routes under " +
        "ultima-nexus.account.web.path, the R2DBC stores of the account tables (selected with `account` in " +
        "ultimanexus.migration.frameworkTables), the rotating refresh tokens with reuse detection, the ver claim " +
        "check that revokes access tokens, the purge of expired tokens, the per-address rate limit and the mail " +
        "transport. Kept separate from the servlet starter so a reactive application never needs Spring MVC or the " +
        "Servlet API on its classpath."

dependencies {
    api(projects.accountCore)
    api(projects.accountStore)
    api(projects.configurationSpringAccount)
    api(projects.configurationSpringSchedule)
    api(projects.configurationSpringSecurityFilterChain)
    api(projects.r2dbcExpiry)
    api(projects.starterSpringApiRateLimitReactive)
    api(projects.starterSpringNotification)
    api(projects.webAccountFlux)
    api(libs.spring.security.oauth2.jose)
    api(libs.spring.security.oauth2.resource.server)
}

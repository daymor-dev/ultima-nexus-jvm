plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.starter)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.library)
}

description =
    "Ultima Nexus JVM Starter - Local accounts for the servlet stack. One dependency that gives a Spring MVC " +
        "application its own sign-in: the sign-in, refresh, sign-out, registration, address confirmation, password " +
        "recovery and change, username and address change, re-authentication and deletion routes under " +
        "ultima-nexus.account.web.path, the JDBC stores of the account tables (selected with `account` in " +
        "ultimanexus.migration.frameworkTables), the rotating refresh tokens with reuse detection, the ver claim " +
        "check that revokes access tokens, the purge of expired tokens, the per-address rate limit and the mail " +
        "transport. Every request waits for the account services on its own thread for at most " +
        "ultima-nexus.account.web.call-timeout. The application supplies the data source and its driver. A reactive " +
        "application uses the reactive account starter instead, which needs neither Spring MVC nor the Servlet API."

dependencies {
    api(projects.accountCore)
    api(projects.accountStore)
    api(projects.configurationSpringAccount)
    api(projects.configurationSpringSchedule)
    api(projects.configurationSpringSecurityFilterChain)
    api(projects.configurationSpringWebMvcPath)
    api(projects.jdbcExpiry)
    api(projects.starterSpringApiRateLimit)
    api(projects.starterSpringNotification)
    api(projects.webAccountMvc)
    api(libs.spring.boot.starter.web)
    api(libs.spring.security.oauth2.jose)
    api(libs.spring.security.oauth2.resource.server)
}

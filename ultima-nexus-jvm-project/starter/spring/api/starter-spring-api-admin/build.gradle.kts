plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.starter)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.library)
}

description =
    "Ultima Nexus JVM Starter - Opt-in operator routes for the servlet and the reactive stack. Pulls in the admin " +
        "auto-config: list the registered schedules and run one now, show the AI quota status and the background-job " +
        "counts per state. A route group exists only when ultima-nexus.admin.<group>.role (schedules, ai-quota, jobs) " +
        "names the role that may call it, so adding the starter exposes nothing by itself. Spring Security must be " +
        "on the classpath; the capability a group reports on (schedules, AI quota, job queue) comes from its own starter. " +
        "Deliberately free of starter-spring-base: that one is the servlet/JPA stack and would flip a reactive " +
        "application to a servlet web application."

dependencies {
    api(projects.applicationContractSchedule)
    api(projects.configurationSpringAdmin)
}

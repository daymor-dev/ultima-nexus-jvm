plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.starter)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.library)
}

description =
    "Ultima Nexus JVM Starter - Opt-in token-bucket rate limiting (Bucket4j) for the reactive stack. The WebFlux " +
        "peer of the servlet rate-limit starter: pulls in the @RateLimited-aware WebFilter, the route WebFilter " +
        "ahead of Spring Security, the rate-limit auto-config, and the in-memory Caffeine backend, so an " +
        "entity's @RateLimit is enforced with the same 429 + Retry-After + IETF RateLimit-* headers + RFC 9457 " +
        "body as on the servlet stack. Kept separate from the servlet starter so a reactive application never " +
        "needs Spring MVC or the Servlet API on its classpath. For clustered deployments add the Bucket4j " +
        "Lettuce module and set ultima-nexus.rate-limit.backend=redis to share bucket state across instances."

dependencies {
    api(projects.configurationSpringRateLimit)
    api(projects.configurationSpringWebfluxRateLimit)
    api(projects.springWebRateLimit)
    api(projects.springWebfluxRateLimit)
}

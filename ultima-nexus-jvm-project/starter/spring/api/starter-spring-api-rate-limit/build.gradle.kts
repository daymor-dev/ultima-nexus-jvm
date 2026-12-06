plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.starter)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.library)
}

description =
    "Ultima Nexus JVM Starter - Opt-in token-bucket rate limiting (Bucket4j) for the servlet stack. Pulls in the " +
        "@RateLimited-aware RateLimitInterceptor, the route filter ahead of Spring Security, the rate-limit " +
        "auto-config, and the in-memory Caffeine backend so an entity's @RateLimit is enforced out of the box " +
        "(429 Too Many Requests + Retry-After + IETF RateLimit-* headers + RFC 9457 body). A reactive " +
        "application uses the reactive rate-limit starter instead, which enforces the same declaration without " +
        "Spring MVC or the Servlet API. For clustered deployments add the Bucket4j Lettuce module and set " +
        "ultima-nexus.rate-limit.backend=redis to share bucket state across instances."

dependencies {
    api(projects.configurationSpringMvcRateLimit)
    api(projects.configurationSpringRateLimit)
    api(projects.springWebMvcRateLimit)
    api(projects.springWebRateLimit)
    api(projects.starterSpringBase)
}

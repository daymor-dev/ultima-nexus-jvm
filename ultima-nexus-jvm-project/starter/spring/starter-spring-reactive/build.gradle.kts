plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.starter)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.library)
}

description =
    "Ultima Nexus JVM Starter - Reactive Spring WebFlux REST API with R2DBC persistence, hexagonal architecture " +
        "pre-wired. Bundles the reactive input and output ports, the reactive WebFlux service and controller base " +
        "interfaces, and the R2DBC persistence runtime the generated reactive output adapter delegates to, together " +
        "with Spring Boot's WebFlux and Data R2DBC starters, which auto-configure the reactive HTTP server, the " +
        "R2dbcEntityTemplate, and the reactive transaction manager. Also bundles the reactive message-driven input " +
        "runtime, the inbound message mapper, and the in-process reactive event publisher, so a " +
        "@ExposeReactiveMessaging entity's generated reactive Function consumers (inbound) and reactive event " +
        "publisher (outbound) have their collaborators wired (the Spring Cloud Stream binder is added per " +
        "application). Add it when an entity is annotated @PersistR2dbc with @ExposeReactiveRest or " +
        "@ExposeReactiveMessaging so its generated reactive stack has every collaborator wired at startup."

dependencies {
    api(projects.applicationContractEvent)
    api(projects.applicationContractFilter)
    api(projects.applicationContractPagination)
    api(projects.applicationContractPatch)
    api(projects.applicationContractUi)
    api(projects.applicationPortInputReactive)
    api(projects.applicationPortOutputReactive)
    api(projects.applicationTostring)
    api(projects.springWebAdapter)
    api(projects.beanValidation)
    api(projects.configurationSpringGrpc)
    api(projects.grpcServiceSupport)
    api(projects.configurationSpringAuditing)
    api(projects.configurationSpringEventConsumer)
    api(projects.configurationSpringGraphql)
    api(projects.springGraphqlResolver)
    api(projects.configurationSpringDiscovery)
    api(projects.httpClientWebclient)
    api(projects.configurationSpringHistoryR2dbc)
    api(projects.configurationSpringWebfluxBulk)
    api(projects.configurationSpringOwnershipRelational)
    api(projects.configurationSpringPrivacyR2dbc)
    api(projects.configurationSpringWebhookR2dbc)
    api(projects.configurationSpringJobR2dbc)
    api(projects.configurationSpringJacksonPatch)
    api(projects.configurationSpringJacksonSerializer)
    api(projects.configurationSpringPatch)
    api(projects.configurationSpringSchedule)
    api(projects.r2dbcExpiry)
    api(projects.configurationSpringStatemachine)
    api(projects.configurationSpringChangefeed)
    api(projects.configurationSpringWebfluxException)
    api(projects.configurationSpringWebfluxLogging)
    api(projects.configurationSpringWebfluxMessaging)
    api(projects.configurationSpringWebfluxPagination)
    api(projects.configurationSpringWebfluxService)
    api(projects.domainIdentifiable)
    api(projects.mapstructConfig)
    api(projects.r2dbcHistory)
    api(projects.r2dbcPrivacy)
    api(projects.r2dbcWebhook)
    api(projects.r2dbcPersistence)
    api(projects.reactorFlow)
    api(projects.springHistory)
    api(projects.springWebPatch)
    api(projects.springWebfluxBulk)
    api(projects.springWebfluxHistory)
    api(projects.springWebfluxPrivacy)
    api(projects.springWebfluxWebhook)
    api(projects.springWebfluxLogging)
    api(projects.springWebfluxMessaging)
    api(projects.springWebfluxPagination)
    api(projects.springWebfluxRest)
    api(projects.springWebfluxService)
    api(projects.springWebfluxStream)
    api(libs.jackson.databind)
    api(libs.jakarta.validation.api)
    api(libs.reactor.core)
    api(libs.spring.boot.starter.data.r2dbc)
    api(libs.spring.boot.starter.webflux)
    api(libs.spring.messaging)
    api(libs.swagger.annotations.jakarta)
}

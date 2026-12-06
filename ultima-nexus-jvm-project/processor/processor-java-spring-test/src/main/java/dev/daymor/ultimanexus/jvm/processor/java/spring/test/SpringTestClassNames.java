/*
 * Copyright (C) 2025 daymor.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package dev.daymor.ultimanexus.jvm.processor.java.spring.test;

import com.squareup.javapoet.ClassName;

/**
 * Constant pool of {@link ClassName} references for every test-tier
 * type the {@code @GenerateTests} processor emits.
 *
 * <p>
 * Centralising the {@code (package, simpleName)} pairs in one place
 * keeps emitter source files free of inline {@code "fqn"} strings —
 * the framework's import discipline applies to JavaPoet
 * {@code ClassName.get(...)} calls just as much as to regular Java
 * imports. Every emitter references the constants below instead of
 * recomputing the pair.
 * </p>
 *
 * {@snippet :
 * builder.addAnnotation(SpringTestClassNames.SPRING_BOOT_TEST);
 * builder.addSuperinterface(SpringTestClassNames.FT_FIND_BY_ID_TEST);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings({
    "PMD.DataClass", "PMD.LongVariable"
})
public final class SpringTestClassNames {

    /** JUnit Jupiter package. */
    public static final String JUPITER_API = "org.junit.jupiter.api";

    /** Spring Boot test package. */
    public static final String SPRING_BOOT_TEST_PKG = "org.springframework.boot.test.context";

    /**
     * Spring Boot 4 autoconfigure package for the RestTestClient annotation.
     *
     * <p>
     * Spring Boot 4 moved {@code @AutoConfigureRestTestClient} out of the
     * {@code spring-boot-test-autoconfigure} module into the dedicated
     * {@code spring-boot-resttestclient} module under
     * {@code org.springframework.boot.resttestclient.autoconfigure}.
     * </p>
     */
    public static final String SPRING_BOOT_AUTOCFG_WEB = "org.springframework.boot.resttestclient.autoconfigure";

    /** Spring Framework context annotation package. */
    public static final String SPRING_CONTEXT_ANNOTATION = "org.springframework.context.annotation";

    /** Spring Framework test context package. */
    public static final String SPRING_TEST_CONTEXT = "org.springframework.test.context";

    /** Spring Framework test web reactive client package. */
    public static final String SPRING_TEST_WEB_CLIENT = "org.springframework.test.web.servlet.client";

    /** Spring Framework test web servlet package. */
    public static final String SPRING_TEST_WEB_SERVLET = "org.springframework.test.web.servlet";

    /**
     * Spring Boot 4 autoconfigure Web MVC slice package.
     *
     * <p>
     * Spring Boot 4 moved {@code @WebMvcTest} / {@code @AutoConfigureMockMvc}
     * out of {@code spring-boot-test-autoconfigure} into the dedicated
     * {@code spring-boot-webmvc-test} module under
     * {@code org.springframework.boot.webmvc.test.autoconfigure}.
     * </p>
     */
    public static final String SPRING_BOOT_AUTOCFG_WEB_MVC = "org.springframework.boot.webmvc.test.autoconfigure";

    /**
     * Spring Boot 4 autoconfigure ORM JPA package.
     *
     * <p>
     * Spring Boot 4 moved {@code @DataJpaTest} out of
     * {@code spring-boot-test-autoconfigure} into the dedicated
     * {@code spring-boot-data-jpa-test} module under
     * {@code org.springframework.boot.data.jpa.test.autoconfigure}.
     * </p>
     */
    public static final String SPRING_BOOT_AUTOCFG_ORM_JPA = "org.springframework.boot.data.jpa.test.autoconfigure";

    /**
     * Spring Boot 4 autoconfigure JPA test-utility package for
     * {@code org.springframework.boot.jpa.test.autoconfigure.TestEntityManager TestEntityManager}.
     *
     * <p>
     * Spring Boot 4 split the JPA-test utility class {@code TestEntityManager}
     * out of the {@code @DataJpaTest} autoconfigure package into the
     * separate {@code spring-boot-jpa-test} module under
     * {@code org.springframework.boot.jpa.test.autoconfigure}.
     * </p>
     */
    public static final String SPRING_BOOT_AUTOCFG_JPA = "org.springframework.boot.jpa.test.autoconfigure";

    /** Spring Boot JDBC test-slice autoconfigure package. */
    public static final String SPRING_BOOT_AUTOCFG_JDBC = "org.springframework.boot.jdbc.test.autoconfigure";

    /** Spring beans factory annotation package. */
    public static final String SPRING_BEANS_ANNOTATION = "org.springframework.beans.factory.annotation";

    /** Mockito core package. */
    public static final String MOCKITO_BEAN = "org.springframework.test.context.bean.override.mockito";

    /** Framework test base package — vendor-neutral. */
    public static final String FT_BASE_PKG = "dev.daymor.ultimanexus.jvm.test.functional.spring";

    /** Framework JPA functional-test package: the entity-manager based base and the Hibernate statement counter. */
    public static final String FT_JPA_PKG = FT_BASE_PKG + ".jpa";

    /** Framework readable FT package. */
    public static final String FT_READABLE_PKG = FT_BASE_PKG + ".readable";

    /** Framework writable FT package. */
    public static final String FT_WRITABLE_PKG = FT_BASE_PKG + ".writable";

    /** Framework pagination FT package. */
    public static final String FT_PAGINATION_PKG = FT_BASE_PKG + ".pagination";

    /** Framework security FT package. */
    public static final String FT_SECURITY_PKG = FT_BASE_PKG + ".security";

    /** Framework conditional-request FT package. */
    public static final String FT_CONDITIONAL_PKG = FT_BASE_PKG + ".conditional";

    /** Framework HATEOAS FT package. */
    public static final String FT_HATEOAS_PKG = FT_BASE_PKG + ".hateoas";

    /** Framework cache FT package. */
    public static final String FT_CACHE_PKG = FT_BASE_PKG + ".cache";

    /** Framework idempotency FT package. */
    public static final String FT_IDEMPOTENCY_PKG = FT_BASE_PKG + ".idempotency";

    /** Framework OpenAPI FT package. */
    public static final String FT_OPENAPI_PKG = FT_BASE_PKG + ".openapi";

    /** Framework CORS FT package. */
    public static final String FT_CORS_PKG = FT_BASE_PKG + ".cors";

    /** Framework tenancy FT package. */
    public static final String FT_TENANCY_PKG = FT_BASE_PKG + ".tenancy";

    /** Framework store-file FT package. */
    public static final String FT_STORE_FILE_PKG = FT_BASE_PKG + ".storefile";

    /** Framework events FT package. */
    public static final String FT_EVENTS_PKG = FT_BASE_PKG + ".events";

    /** Framework batch FT package. */
    public static final String FT_BATCH_PKG = FT_BASE_PKG + ".batch";

    /** Framework CLI FT package. */
    public static final String FT_CLI_PKG = FT_BASE_PKG + ".cli";

    /** Framework messaging FT package. */
    public static final String FT_MESSAGING_PKG = FT_BASE_PKG + ".messaging";

    /** Spring Cloud Stream test-binder package. */
    public static final String TEST_BINDER_PKG = "org.springframework.cloud.stream.binder.test";

    /** Framework actuator FT package. */
    public static final String FT_ACTUATOR_PKG = FT_BASE_PKG + ".actuator";

    /** Framework disabled-operation FT package. */
    public static final String FT_DISABLED_PKG = FT_BASE_PKG + ".disabled";

    /** Framework exception-handler FT package. */
    public static final String FT_EXCEPTION_PKG = FT_BASE_PKG + ".exception";

    /** Framework aggregate FT package. */
    public static final String FT_AGGREGATE_PKG = FT_BASE_PKG + ".aggregate";

    /** Framework full-text-search FT package. */
    public static final String FT_FULLTEXT_PKG = FT_BASE_PKG + ".fulltext";

    /** Framework on-the-fly projection FT package. */
    public static final String FT_PROJECTION_PKG = FT_BASE_PKG + ".projection";

    /** Framework named-projection FT package. */
    public static final String FT_NAMED_PROJECTION_PKG = FT_BASE_PKG + ".namedprojection";

    /** Framework expand FT package. */
    public static final String FT_EXPAND_PKG = FT_BASE_PKG + ".expand";

    /** Framework count FT package. */
    public static final String FT_COUNT_PKG = FT_BASE_PKG + ".count";

    /** Framework business-action FT package. */
    public static final String FT_ACTION_PKG = FT_BASE_PKG + ".action";

    /** Framework observability FT package. */
    public static final String FT_OBSERVABILITY_PKG = FT_BASE_PKG + ".observability";

    /** Framework outbound-HTTP FT package. */
    public static final String FT_HTTP_PKG = FT_BASE_PKG + ".http";

    /** Framework outbound-AI FT package. */
    public static final String FT_AI_PKG = FT_BASE_PKG + ".ai";

    /** Framework rate-limit FT package. */
    public static final String FT_RATE_LIMIT_PKG = FT_BASE_PKG + ".ratelimit";

    /** Framework PATCH-strategy FT package. */
    public static final String FT_PATCH_STRATEGY_PKG = FT_BASE_PKG + ".patchstrategy";

    /** Framework SPLIT-DTO FT package. */
    public static final String FT_SPLIT_DTO_PKG = FT_BASE_PKG + ".splitdto";

    /** Framework relationship-link FT package. */
    public static final String FT_RELATIONSHIP_LINK_PKG = FT_BASE_PKG + ".relationshiplink";

    /** Framework relationship-traversal FT package. */
    public static final String FT_RELATIONSHIP_TRAVERSAL_PKG = FT_BASE_PKG + ".relationshiptraversal";

    /** Framework relationship-patch FT package. */
    public static final String FT_RELATIONSHIP_PATCH_PKG = FT_BASE_PKG + ".relationshippatch";

    /** Framework integration test base package. */
    public static final String IT_BASE_PKG = "dev.daymor.ultimanexus.jvm.test.integration.spring";

    /** Framework data IT package (readable). */
    public static final String IT_DATA_READABLE_PKG = IT_BASE_PKG + ".data.readable";

    /** Framework data IT package (writable). */
    public static final String IT_DATA_WRITABLE_PKG = IT_BASE_PKG + ".data.writable";

    /** Framework MVC IT package (readable). */
    public static final String IT_WEB_MVC_READABLE_PKG = IT_BASE_PKG + ".web.mvc.readable";

    /** Framework infrastructure readable data-port package. */
    public static final String INFRA_DATA_READABLE_PKG
        = "dev.daymor.ultimanexus.jvm.infrastructure.spring.data.readable";

    /** Framework infrastructure writable data-port package. */
    public static final String INFRA_DATA_WRITABLE_PKG
        = "dev.daymor.ultimanexus.jvm.infrastructure.spring.data.writable";

    /** Jakarta Persistence package. */
    public static final String JAKARTA_PERSISTENCE_PKG = "jakarta.persistence";

    /** Framework Postgres test config (functional). */
    public static final ClassName POSTGRES_CONTAINER_TEST_CONFIG
        = ClassName.get(FT_BASE_PKG, "PostgresContainerTestConfig");

    /** Framework Hibernate-statistics test config (functional) — enables the per-query count assertion. */
    public static final ClassName HIBERNATE_STATISTICS_TEST_CONFIG
        = ClassName.get(FT_JPA_PKG, "HibernateStatisticsTestConfig");

    /** The functional-test base of a JPA entity: the entity-manager factory and the Hibernate truncation. */
    public static final ClassName FT_JPA_TEST_BASE = ClassName.get(FT_JPA_PKG, "FTJpaTestBase");

    /** {@code Awaitility} — polls the read side until an over-HTTP seed becomes visible on the reactive pool. */
    public static final ClassName AWAITILITY = ClassName.get("org.awaitility", "Awaitility");

    /** {@code Duration} — the poll timeout and interval for the over-HTTP seed read barrier. */
    public static final ClassName DURATION = ClassName.get("java.time", "Duration");

    /** {@code EventPublisherPort} — mocked when a guarded transition use case publishes a transition event. */
    public static final ClassName EVENT_PUBLISHER_PORT
        = ClassName.get("dev.daymor.ultimanexus.jvm.application.contract.event", "EventPublisherPort");

    /** {@code TransitionHistoryPort} — mocked when a guarded transition use case records history. */
    public static final ClassName TRANSITION_HISTORY_PORT
        = ClassName.get("dev.daymor.ultimanexus.jvm.application.contract.statemachine", "TransitionHistoryPort");

    /** JUnit Jupiter {@code @Test}. */
    public static final ClassName JUNIT_TEST = ClassName.get(JUPITER_API, "Test");

    /** JUnit Jupiter {@code @BeforeEach}. */
    public static final ClassName JUNIT_BEFORE_EACH = ClassName.get(JUPITER_API, "BeforeEach");

    /** JUnit Jupiter {@code @AfterEach}. */
    public static final ClassName JUNIT_AFTER_EACH = ClassName.get(JUPITER_API, "AfterEach");

    /** Spring TestContext {@code @BeforeTransaction}: runs before the test transaction opens. */
    public static final ClassName BEFORE_TX = ClassName.get(SPRING_TEST_CONTEXT + ".transaction", "BeforeTransaction");

    /** Spring TestContext {@code @AfterTransaction}: runs after the test transaction ends. */
    public static final ClassName AFTER_TX = BEFORE_TX.peerClass("AfterTransaction");

    /** JUnit Jupiter {@code @DisplayName}. */
    public static final ClassName JUNIT_DISPLAY_NAME = ClassName.get(JUPITER_API, "DisplayName");

    /** JUnit Jupiter {@code @ExtendWith}. */
    public static final ClassName JUNIT_EXTEND_WITH = ClassName.get(JUPITER_API + ".extension", "ExtendWith");

    /** Mockito core package. */
    public static final String MOCKITO_PKG = "org.mockito";

    /** Mockito {@code @Mock}. */
    public static final ClassName MOCKITO_MOCK = ClassName.get(MOCKITO_PKG, "Mock");

    /** Mockito JUnit-5 {@code MockitoExtension}. */
    public static final ClassName MOCKITO_EXTENSION = ClassName.get(MOCKITO_PKG + ".junit.jupiter", "MockitoExtension");

    /** Mockito {@code BDDMockito} — the BDD given/then static-import facade. */
    public static final ClassName BDD_MOCKITO = ClassName.get(MOCKITO_PKG, "BDDMockito");

    /** Mockito {@code Mockito} — the core facade used to build a self-returning builder mock. */
    public static final ClassName MOCKITO = ClassName.get(MOCKITO_PKG, "Mockito");

    /** Mockito {@code Answers} — supplies {@code RETURNS_SELF} for a fluent-builder mock. */
    public static final ClassName MOCKITO_ANSWERS = ClassName.get(MOCKITO_PKG, "Answers");

    /** The {@code java.util} package. */
    public static final String JAVA_UTIL_PKG = "java.util";

    /** {@code java.util.Optional} — wraps the loaded entity in a find-by-id stub. */
    public static final ClassName OPTIONAL = ClassName.get(JAVA_UTIL_PKG, "Optional");

    /** JUnit Jupiter {@code @Tag}. */
    public static final ClassName JUNIT_TAG = ClassName.get(JUPITER_API, "Tag");

    /** JUnit Jupiter {@code @Tags}. */
    public static final ClassName JUNIT_TAGS = ClassName.get(JUPITER_API, "Tags");

    /** JUnit Jupiter parallel-execution sub-package. */
    public static final String JUPITER_PARALLEL = JUPITER_API + ".parallel";

    /** JUnit Jupiter parallel-execution {@code @Execution}. */
    public static final ClassName JUNIT_EXECUTION = ClassName.get(JUPITER_PARALLEL, "Execution");

    /** JUnit Jupiter parallel {@code ExecutionMode}. */
    public static final ClassName JUNIT_EXECUTION_MODE = ClassName.get(JUPITER_PARALLEL, "ExecutionMode");

    /** Spring {@code @SpringBootTest}. */
    public static final ClassName SPRING_BOOT_TEST = ClassName.get(SPRING_BOOT_TEST_PKG, "SpringBootTest");

    /** Spring {@code @SpringBootTest.WebEnvironment}. */
    public static final ClassName SPRING_BOOT_WEB_ENVIRONMENT
        = ClassName.get(SPRING_BOOT_TEST_PKG + ".SpringBootTest", "WebEnvironment");

    /** Spring {@code @AutoConfigureRestTestClient}. */
    public static final ClassName AUTO_CONFIGURE_REST_TEST_CLIENT
        = ClassName.get(SPRING_BOOT_AUTOCFG_WEB, "AutoConfigureRestTestClient");

    /** Spring {@code @Import}. */
    public static final ClassName SPRING_IMPORT = ClassName.get(SPRING_CONTEXT_ANNOTATION, "Import");

    /** Framework {@code TransitionScopes}, which holds the party a running transition is reserved to. */
    public static final ClassName TRANSITION_SCOPES
        = ClassName.get("dev.daymor.ultimanexus.jvm.application.contract.security", "TransitionScopes");

    /** Spring Boot {@code @TestConfiguration}. */
    public static final ClassName TEST_CONFIGURATION = ClassName.get(SPRING_BOOT_TEST_PKG, "TestConfiguration");

    /** Spring {@code @ActiveProfiles}. */
    public static final ClassName ACTIVE_PROFILES = ClassName.get(SPRING_TEST_CONTEXT, "ActiveProfiles");

    /** Spring {@code @TestPropertySource}. */
    public static final ClassName TEST_PROPERTY_SOURCE = ClassName.get(SPRING_TEST_CONTEXT, "TestPropertySource");

    /** The framework's turnkey secured-FT authentication fixture. */
    public static final ClassName SECURED_FT_TEST_CONFIG = ClassName.get(FT_SECURITY_PKG, "SecuredFtTestConfig");

    /** Spring's {@code Environment}, the properties of the started application. */
    public static final ClassName SPRING_ENVIRONMENT = ClassName.get("org.springframework.core.env", "Environment");

    /** The framework's role-bearing test-JWT factory. */
    public static final ClassName JWT_TEST_FACTORY = ClassName.get(FT_SECURITY_PKG, "JwtTestFactory");

    /** The framework's turnkey observation-FT fixture (contributes a {@code TestObservationRegistry}). */
    public static final ClassName OBSERVATION_FT_TEST_CONFIG
        = ClassName.get(FT_OBSERVABILITY_PKG, "ObservationFtTestConfig");

    /** The framework's outbound-AI FT fixture (substitutes a recording AI port). */
    public static final ClassName AI_STUB_TEST_CONFIG = ClassName.get(FT_AI_PKG, "AiStubTestConfig");

    /** {@code java.util.UUID} — used to name an id for a store-free entity's seed helper. */
    public static final ClassName UUID = ClassName.get(JAVA_UTIL_PKG, "UUID");

    /** {@code java.util.Objects} — asserts a directly inserted reactive seed row came back. */
    public static final ClassName OBJECTS = ClassName.get(JAVA_UTIL_PKG, "Objects");

    /** Micrometer {@code TestObservationRegistry} — autowired into an observability FT. */
    public static final ClassName TEST_OBSERVATION_REGISTRY
        = ClassName.get("io.micrometer.observation.tck", "TestObservationRegistry");

    /** Spring {@code @Autowired}. */
    public static final ClassName AUTOWIRED = ClassName.get(SPRING_BEANS_ANNOTATION, "Autowired");

    /** Spring {@code @Qualifier}. */
    public static final ClassName QUALIFIER = ClassName.get(SPRING_BEANS_ANNOTATION, "Qualifier");

    /** Spring {@code RestTestClient}. */
    public static final ClassName REST_TEST_CLIENT = ClassName.get(SPRING_TEST_WEB_CLIENT, "RestTestClient");

    /** Spring {@code WebTestClient}, the reactive stack's peer of {@code RestTestClient}. */
    public static final ClassName WEB_TEST_CLIENT
        = ClassName.get("org.springframework.test.web.reactive.server", "WebTestClient");

    /** Spring {@code @LocalServerPort}, which a reactive test needs to bind its client by hand. */
    public static final ClassName LOCAL_SERVER_PORT
        = ClassName.get("org.springframework.boot.test.web.server", "LocalServerPort");

    /** The package the neutral test client lives in. */
    public static final String FT_CLIENT_PKG = FT_BASE_PKG + ".client";

    /** The framework's stack-neutral test client. */
    public static final ClassName HTTP_TEST_CLIENT = ClassName.get(FT_CLIENT_PKG, "HttpTestClient");

    /** The factory binding a Spring test client to {@link #HTTP_TEST_CLIENT}. */
    public static final ClassName HTTP_TEST_CLIENTS = ClassName.get(FT_CLIENT_PKG, "HttpTestClients");

    /** The create body of a row a test seeds over HTTP, taken from the row its test-data builder produces. */
    public static final ClassName HTTP_SEEDED_BODIES = ClassName.get(FT_CLIENT_PKG, "SeededRequestBodies");

    /** Reads back the id of an entity the application created for a test that seeds over HTTP. */
    public static final ClassName HTTP_SEEDED_IDS = ClassName.get(FT_CLIENT_PKG, "HttpSeededIds");

    /** Spring HTTP package. */
    public static final String SPRING_HTTP_PKG = "org.springframework.http";

    /** Spring {@code HttpMethod}. */
    public static final ClassName HTTP_METHOD = ClassName.get(SPRING_HTTP_PKG, "HttpMethod");

    /** Jakarta {@code EntityManagerFactory}. */
    public static final ClassName ENTITY_MANAGER_FACTORY
        = ClassName.get(JAKARTA_PERSISTENCE_PKG, "EntityManagerFactory");

    /** Spring Data {@code @DataJpaTest}. */
    public static final ClassName DATA_JPA_TEST = ClassName.get(SPRING_BOOT_AUTOCFG_ORM_JPA, "DataJpaTest");

    /** {@code @AutoConfigureTestDatabase} — keeps the real datasource for a slice. */
    public static final ClassName AUTO_CONFIGURE_TEST_DATABASE
        = ClassName.get(SPRING_BOOT_AUTOCFG_JDBC, "AutoConfigureTestDatabase");

    /** {@code AutoConfigureTestDatabase.Replace} — the datasource-replacement policy. */
    public static final ClassName TEST_DATABASE_REPLACE = AUTO_CONFIGURE_TEST_DATABASE.nestedClass("Replace");

    /** Spring Boot {@code TestEntityManager}, auto-configured by {@code @DataJpaTest}. */
    public static final ClassName TEST_ENTITY_MANAGER = ClassName.get(SPRING_BOOT_AUTOCFG_JPA, "TestEntityManager");

    /** Reactor {@code StepVerifier} — drives a reactive use case's publisher in a unit test. */
    public static final ClassName STEP_VERIFIER = ClassName.get("reactor.test", "StepVerifier");

    /** Spring {@code @WebFluxTest} — the reactive peer of {@code @WebMvcTest}. */
    public static final ClassName WEB_FLUX_TEST
        = ClassName.get("org.springframework.boot.webflux.test.autoconfigure", "WebFluxTest");

    /** Spring {@code @WebMvcTest}. */
    public static final ClassName WEB_MVC_TEST = ClassName.get(SPRING_BOOT_AUTOCFG_WEB_MVC, "WebMvcTest");

    /** Spring {@code @AutoConfigureMockMvc}. */
    public static final ClassName AUTO_CONFIGURE_MOCK_MVC
        = ClassName.get(SPRING_BOOT_AUTOCFG_WEB_MVC, "AutoConfigureMockMvc");

    /** Spring {@code MockBean} successor in Spring 7 — {@code @MockitoBean}. */
    public static final ClassName MOCKITO_BEAN_ANNOTATION = ClassName.get(MOCKITO_BEAN, "MockitoBean");

    /** Spring {@code MockMvc}. */
    public static final ClassName MOCK_MVC = ClassName.get(SPRING_TEST_WEB_SERVLET, "MockMvc");

    /** Spring {@code MockMvcRequestBuilders} — builds the slice-test HTTP request. */
    public static final ClassName MOCK_MVC_REQUEST_BUILDERS
        = ClassName.get(SPRING_TEST_WEB_SERVLET + ".request", "MockMvcRequestBuilders");

    /** Spring {@code MediaType} — the JSON content type for slice-test request bodies. */
    public static final ClassName MEDIA_TYPE = ClassName.get(SPRING_HTTP_PKG, "MediaType");

    /** Spring {@code ResponseEntity} — the reply a stubbed MVC input adapter returns. */
    public static final ClassName RESPONSE_ENTITY = ClassName.get(SPRING_HTTP_PKG, "ResponseEntity");

    /** AssertJ {@code Assertions}. */
    public static final ClassName ASSERTJ_ASSERTIONS = ClassName.get("org.assertj.core.api", "Assertions");

    /** Framework {@code FTFindByIdTest}. */
    public static final ClassName FT_FIND_BY_ID_TEST = ClassName.get(FT_READABLE_PKG, "FTFindByIdTest");

    /** Framework {@code FTExistsByIdTest}. */
    public static final ClassName FT_EXISTS_BY_ID_TEST = ClassName.get(FT_READABLE_PKG, "FTExistsByIdTest");

    /** Framework {@code FTBusinessKeyLookupTest}. */
    public static final ClassName FT_BUSINESS_KEY_LOOKUP_TEST
        = ClassName.get(FT_READABLE_PKG, "FTBusinessKeyLookupTest");

    /** Framework {@code FTSaveTest}. */
    public static final ClassName FT_SAVE_TEST = ClassName.get(FT_WRITABLE_PKG, "FTSaveTest");

    /** Framework {@code FTAsyncSaveTest}. */
    public static final ClassName FT_ASYNC_SAVE_TEST = ClassName.get(FT_WRITABLE_PKG, "FTAsyncSaveTest");

    /** Framework {@code FTAsyncBulkSaveTest}. */
    public static final ClassName FT_ASYNC_BULK_SAVE_TEST = ClassName.get(FT_WRITABLE_PKG, "FTAsyncBulkSaveTest");

    /** Framework {@code FTUpdateByIdTest}. */
    public static final ClassName FT_UPDATE_BY_ID_TEST = ClassName.get(FT_WRITABLE_PKG, "FTUpdateByIdTest");

    /** Framework {@code FTPatchByIdTest}. */
    public static final ClassName FT_PATCH_BY_ID_TEST = ClassName.get(FT_WRITABLE_PKG, "FTPatchByIdTest");

    /** Framework {@code FTDeleteByIdTest}. */
    public static final ClassName FT_DELETE_BY_ID_TEST = ClassName.get(FT_WRITABLE_PKG, "FTDeleteByIdTest");

    /** Framework {@code FTSoftDeleteRestoreTest}. */
    public static final ClassName FT_SOFT_DELETE_RESTORE_TEST
        = ClassName.get(FT_WRITABLE_PKG, "FTSoftDeleteRestoreTest");

    /** Framework {@code FTBulkSaveTest}. */
    public static final ClassName FT_BULK_SAVE_TEST = ClassName.get(FT_WRITABLE_PKG, "FTBulkSaveTest");

    /** Framework {@code FTBulkUpdateTest}. */
    public static final ClassName FT_BULK_UPDATE_TEST = ClassName.get(FT_WRITABLE_PKG, "FTBulkUpdateTest");

    /** Framework {@code FTBulkPatchTest}. */
    public static final ClassName FT_BULK_PATCH_TEST = ClassName.get(FT_WRITABLE_PKG, "FTBulkPatchTest");

    /** Framework {@code FTBulkDeleteByIdsTest}. */
    public static final ClassName FT_BULK_DELETE_BY_IDS_TEST = ClassName.get(FT_WRITABLE_PKG, "FTBulkDeleteByIdsTest");

    /** Framework {@code FTOwnedBulkDeleteByIdsTest} — the bulk-delete suite of an entity declaring row ownership. */
    public static final ClassName FT_OWNED_BULK_DELETE_BY_IDS_TEST
        = ClassName.get(FT_WRITABLE_PKG, "FTOwnedBulkDeleteByIdsTest");

    /** Framework {@code FTFilteredUpdateTest}. */
    public static final ClassName FT_FILTERED_UPDATE_TEST = ClassName.get(FT_WRITABLE_PKG, "FTFilteredUpdateTest");

    /** Framework {@code FTFilteredPatchTest}. */
    public static final ClassName FT_FILTERED_PATCH_TEST = ClassName.get(FT_WRITABLE_PKG, "FTFilteredPatchTest");

    /** Framework {@code FTFilteredDeleteTest}. */
    public static final ClassName FT_FILTERED_DELETE_TEST = ClassName.get(FT_WRITABLE_PKG, "FTFilteredDeleteTest");

    /** Framework {@code FTFindAllTest}. */
    public static final ClassName FT_FIND_ALL_TEST = ClassName.get(FT_PAGINATION_PKG, "FTFindAllTest");

    /** Framework {@code FTCursorPaginationTest}. */
    public static final ClassName FT_CURSOR_PAGINATION_TEST
        = ClassName.get(FT_PAGINATION_PKG, "FTCursorPaginationTest");

    /** Framework {@code FTFilterableFindAllTest}. */
    public static final ClassName FT_FILTERABLE_FIND_ALL_TEST
        = ClassName.get(FT_PAGINATION_PKG, "FTFilterableFindAllTest");

    /** Framework {@code FTFilterableFindAllTest.FilterScenario}. */
    public static final ClassName FT_FILTER_SCENARIO = FT_FILTERABLE_FIND_ALL_TEST.nestedClass("FilterScenario");

    /** Framework {@code FTFilterableFindAllTest.FilterAnchors}. */
    public static final ClassName FT_FILTER_ANCHORS = FT_FILTERABLE_FIND_ALL_TEST.nestedClass("FilterAnchors");

    /** Framework {@code FTFilterableFindAllTest.FilterCounts}. */
    public static final ClassName FT_FILTER_COUNTS = FT_FILTERABLE_FIND_ALL_TEST.nestedClass("FilterCounts");

    /** Framework {@code FTSecuredAccessTest}. */
    public static final ClassName FT_SECURED_ACCESS_TEST = ClassName.get(FT_SECURITY_PKG, "FTSecuredAccessTest");

    /** Framework {@code FTConditionalRequestTest}. */
    public static final ClassName FT_CONDITIONAL_REQUEST_TEST
        = ClassName.get(FT_CONDITIONAL_PKG, "FTConditionalRequestTest");

    /** Framework {@code FTConditionalWriteRequestTest}. */
    public static final ClassName FT_CONDITIONAL_WRITE_REQUEST_TEST
        = ClassName.get(FT_CONDITIONAL_PKG, "FTConditionalWriteRequestTest");

    /** Framework {@code FTHateoasLinksTest}. */
    public static final ClassName FT_HATEOAS_LINKS_TEST = ClassName.get(FT_HATEOAS_PKG, "FTHateoasLinksTest");

    /** Framework {@code FTStoreFileRangeTest}, which extends {@code FTStoreFileTest}. */
    public static final ClassName FT_STORE_FILE_RANGE_TEST = ClassName.get(FT_STORE_FILE_PKG, "FTStoreFileRangeTest");

    /** Framework {@code FTStoreFileSingleTest}, which extends {@code FTStoreFileTest}. */
    public static final ClassName FT_STORE_FILE_SINGLE_TEST = ClassName.get(FT_STORE_FILE_PKG, "FTStoreFileSingleTest");

    /** Framework {@code FTEventsTest}. */
    public static final ClassName FT_EVENTS_TEST = ClassName.get(FT_EVENTS_PKG, "FTEventsTest");

    /** Framework {@code FTEventRecorder}. */
    public static final ClassName FT_EVENT_RECORDER = ClassName.get(FT_EVENTS_PKG, "FTEventRecorder");

    /** Framework {@code EventRecorderTestConfig}. */
    public static final ClassName EVENT_RECORDER_TEST_CONFIG = ClassName.get(FT_EVENTS_PKG, "EventRecorderTestConfig");

    /** Framework {@code FTMessagingWriteTest}. */
    public static final ClassName FT_MESSAGING_WRITE_TEST = ClassName.get(FT_MESSAGING_PKG, "FTMessagingWriteTest");

    /** Framework {@code FTMessagingPatchTest}. */
    public static final ClassName FT_MESSAGING_PATCH_TEST = ClassName.get(FT_MESSAGING_PKG, "FTMessagingPatchTest");

    /** Framework {@code FTMessagingRestoreTest}. */
    public static final ClassName FT_MESSAGING_RESTORE_TEST = ClassName.get(FT_MESSAGING_PKG, "FTMessagingRestoreTest");

    /** Framework {@code FTMessagingBulkTest}. */
    public static final ClassName FT_MESSAGING_BULK_TEST = ClassName.get(FT_MESSAGING_PKG, "FTMessagingBulkTest");

    /** Framework {@code FTMessagingActionTest}. */
    public static final ClassName FT_MESSAGING_ACTION_TEST = ClassName.get(FT_MESSAGING_PKG, "FTMessagingActionTest");

    /** Framework {@code FTMessagingActionTest.MessagingActionInvocation}. */
    public static final ClassName FT_MESSAGING_ACTION_INVOCATION
        = FT_MESSAGING_ACTION_TEST.nestedClass("MessagingActionInvocation");

    /** Framework {@code FTReactiveMessagingActionTest}. */
    public static final ClassName FT_REACTIVE_MESSAGING_ACTION_TEST
        = ClassName.get(FT_MESSAGING_PKG, "FTReactiveMessagingActionTest");

    /** Framework {@code FTReactiveMessagingWriteTest}. */
    public static final ClassName FT_REACTIVE_MESSAGING_WRITE_TEST
        = ClassName.get(FT_MESSAGING_PKG, "FTReactiveMessagingWriteTest");

    /** Framework {@code FTReactiveMessagingEventsTest}. */
    public static final ClassName FT_REACTIVE_MESSAGING_EVENTS_TEST
        = ClassName.get(FT_MESSAGING_PKG, "FTReactiveMessagingEventsTest");

    /** Framework {@code FTReactiveMessagingPatchTest}. */
    public static final ClassName FT_REACTIVE_MESSAGING_PATCH_TEST
        = ClassName.get(FT_MESSAGING_PKG, "FTReactiveMessagingPatchTest");

    /** Framework {@code FTReactiveMessagingRestoreTest}. */
    public static final ClassName FT_REACTIVE_MESSAGING_RESTORE_TEST
        = ClassName.get(FT_MESSAGING_PKG, "FTReactiveMessagingRestoreTest");

    /** Framework {@code FTReactiveMessagingBulkTest}. */
    public static final ClassName FT_REACTIVE_MESSAGING_BULK_TEST
        = ClassName.get(FT_MESSAGING_PKG, "FTReactiveMessagingBulkTest");

    /** Framework {@code FTReactiveMessagingBulkUpdateTest}. */
    public static final ClassName FT_REACTIVE_MESSAGING_BULK_UPDATE_TEST
        = ClassName.get(FT_MESSAGING_PKG, "FTReactiveMessagingBulkUpdateTest");

    /** Spring {@code DatabaseClient} the reactive messaging test asserts writes against. */
    public static final ClassName DATABASE_CLIENT = ClassName.get("org.springframework.r2dbc.core", "DatabaseClient");

    /** Framework {@code FTMessagingLinkTest}. */
    public static final ClassName FT_MESSAGING_LINK_TEST = ClassName.get(FT_MESSAGING_PKG, "FTMessagingLinkTest");

    /** Framework {@code FTMessagingLinkTest.MessagingLinkInvocation}. */
    public static final ClassName FT_MESSAGING_LINK_INVOCATION
        = FT_MESSAGING_LINK_TEST.nestedClass("MessagingLinkInvocation");

    /** Framework {@code FTMessagingLinkTest.MessagingLinkInvocation.Target}. */
    public static final ClassName FT_MESSAGING_LINK_TARGET = FT_MESSAGING_LINK_INVOCATION.nestedClass("Target");

    /** Framework {@code FTMessagingEventsTest}. */
    public static final ClassName FT_MESSAGING_EVENTS_TEST = ClassName.get(FT_MESSAGING_PKG, "FTMessagingEventsTest");

    /** Framework {@code FTMessagingRelaySaveTest}. */
    public static final ClassName FT_MESSAGING_RELAY_SAVE_TEST
        = ClassName.get(FT_MESSAGING_PKG, "FTMessagingRelaySaveTest");

    /** Framework {@code FTMessagingRelayUpdateTest}. */
    public static final ClassName FT_MESSAGING_RELAY_UPDATE_TEST
        = ClassName.get(FT_MESSAGING_PKG, "FTMessagingRelayUpdateTest");

    /** Framework {@code FTMessagingRelayDeleteTest}. */
    public static final ClassName FT_MESSAGING_RELAY_DELETE_TEST
        = ClassName.get(FT_MESSAGING_PKG, "FTMessagingRelayDeleteTest");

    /** Framework {@code RelayedEventRecorder} the relay suites assert against. */
    public static final ClassName RELAYED_EVENT_RECORDER = ClassName.get(FT_MESSAGING_PKG, "RelayedEventRecorder");

    /** Framework {@code RelayEventRecorderTestConfig} registering the relayed-event recorder. */
    public static final ClassName RELAY_EVENT_RECORDER_TEST_CONFIG
        = ClassName.get(FT_MESSAGING_PKG, "RelayEventRecorderTestConfig");

    /** Framework {@code MessagingFailureRecorder} every messaging suite checks each command against. */
    public static final ClassName MESSAGING_FAILURE_RECORDER
        = ClassName.get(FT_MESSAGING_PKG, "MessagingFailureRecorder");

    /** Framework {@code MessagingFailureRecorderTestConfig} subscribing the recorder to the error channel. */
    public static final ClassName MESSAGING_FAILURE_RECORDER_TEST_CONFIG
        = ClassName.get(FT_MESSAGING_PKG, "MessagingFailureRecorderTestConfig");

    /** Spring Cloud Stream {@code InputDestination} the messaging test sends through. */
    public static final ClassName INPUT_DESTINATION = ClassName.get(TEST_BINDER_PKG, "InputDestination");

    /** Spring Cloud Stream {@code TestChannelBinderConfiguration} supplying the test binder. */
    public static final ClassName TEST_CHANNEL_BINDER_CONFIGURATION
        = ClassName.get(TEST_BINDER_PKG, "TestChannelBinderConfiguration");

    /** The application {@code BaseSerializer} a messaging test builds payloads with. */
    public static final ClassName BASE_SERIALIZER
        = ClassName.get("dev.daymor.ultimanexus.jvm.adapter.serializer", "BaseSerializer");

    /** {@code javax.sql.DataSource} the messaging test asserts writes against. */
    public static final ClassName DATA_SOURCE = ClassName.get("javax.sql", "DataSource");

    /** Framework {@code FTCliWriteTest}. */
    public static final ClassName FT_CLI_WRITE_TEST = ClassName.get(FT_CLI_PKG, "FTCliWriteTest");

    /** Framework {@code FTCliBusinessKeyTest}. */
    public static final ClassName FT_CLI_BUSINESS_KEY_TEST = ClassName.get(FT_CLI_PKG, "FTCliBusinessKeyTest");

    /** Spring {@code ApplicationContext} the CLI test collects command-group beans from. */
    public static final ClassName APPLICATION_CONTEXT
        = ClassName.get("org.springframework.context", "ApplicationContext");

    /** picocli {@code CommandLine.IFactory} the CLI test resolves command beans through. */
    public static final ClassName PICOCLI_FACTORY = ClassName.get("picocli", "CommandLine").nestedClass("IFactory");

    /** Framework {@code FTHateoasRelationshipLinksTest}. */
    public static final ClassName FT_HATEOAS_RELATIONSHIP_LINKS_TEST
        = ClassName.get(FT_HATEOAS_PKG, "FTHateoasRelationshipLinksTest");

    /** Framework {@code FTHateoasRelationshipLinksTest.RelationshipLinkSeed}. */
    public static final ClassName FT_HATEOAS_RELATIONSHIP_LINK_SEED
        = FT_HATEOAS_RELATIONSHIP_LINKS_TEST.nestedClass("RelationshipLinkSeed");

    /** Framework {@code FTCacheControlHeaderTest}. */
    public static final ClassName FT_CACHE_CONTROL_TEST = ClassName.get(FT_CACHE_PKG, "FTCacheControlHeaderTest");

    /** Framework {@code FTCacheStatisticsActuatorTest}. */
    public static final ClassName FT_CACHE_STATISTICS_ACTUATOR_TEST
        = ClassName.get(FT_CACHE_PKG, "FTCacheStatisticsActuatorTest");

    /** Framework {@code FTIdempotencyKeyTest}. */
    public static final ClassName FT_IDEMPOTENCY_KEY_TEST = ClassName.get(FT_IDEMPOTENCY_PKG, "FTIdempotencyKeyTest");

    /** Framework {@code FTOpenApiSpecTest}. */
    public static final ClassName FT_OPENAPI_SPEC_TEST = ClassName.get(FT_OPENAPI_PKG, "FTOpenApiSpecTest");

    /** Framework {@code FTOpenApiVaryHeaderTest}. */
    public static final ClassName FT_OPENAPI_VARY_HEADER_TEST
        = ClassName.get(FT_OPENAPI_PKG, "FTOpenApiVaryHeaderTest");

    /** Framework {@code FTOpenApiDeprecationHeadersTest}. */
    public static final ClassName FT_OPENAPI_DEPRECATION_TEST
        = ClassName.get(FT_OPENAPI_PKG, "FTOpenApiDeprecationHeadersTest");

    /** Framework {@code FTOpenApiStatusMatrixTest}. */
    public static final ClassName FT_OPENAPI_STATUS_MATRIX_TEST
        = ClassName.get(FT_OPENAPI_PKG, "FTOpenApiStatusMatrixTest");

    /** Swagger {@code io.swagger.v3.oas.models.OpenAPI} — the parsed-spec return type. */
    public static final ClassName SWAGGER_OPEN_API = ClassName.get("io.swagger.v3.oas.models", "OpenAPI");

    /** Framework {@code OpenApiSpecs}, which the generated {@code parseOpenApiSpec()} hooks parse the document with. */
    public static final ClassName FT_OPENAPI_SPECS = ClassName.get(FT_OPENAPI_PKG, "OpenApiSpecs");

    /** Framework {@code FTRateLimitTest}. */
    public static final ClassName FT_RATE_LIMIT_TEST = ClassName.get(FT_RATE_LIMIT_PKG, "FTRateLimitTest");

    /** Framework {@code FTRateLimitThrottleTest}. */
    public static final ClassName FT_RATE_THROTTLE_TEST = ClassName.get(FT_RATE_LIMIT_PKG, "FTRateLimitThrottleTest");

    /** Framework {@code FTCorsPreflightTest}. */
    public static final ClassName FT_CORS_PREFLIGHT_TEST = ClassName.get(FT_CORS_PKG, "FTCorsPreflightTest");

    /** Framework {@code FTDisabledOperationTest}. */
    public static final ClassName FT_DISABLED_OPERATION_TEST
        = ClassName.get(FT_DISABLED_PKG, "FTDisabledOperationTest");

    /** Framework {@code FTExceptionHandlerTest}. */
    public static final ClassName FT_EXCEPTION_HANDLER_TEST = ClassName.get(FT_EXCEPTION_PKG, "FTExceptionHandlerTest");

    /** Framework {@code FTActuatorHealthTest}. */
    public static final ClassName FT_ACTUATOR_HEALTH_TEST = ClassName.get(FT_ACTUATOR_PKG, "FTActuatorHealthTest");

    /** Framework {@code FTActuatorInfoTest}. */
    public static final ClassName FT_ACTUATOR_INFO_TEST = ClassName.get(FT_ACTUATOR_PKG, "FTActuatorInfoTest");

    /** Framework {@code FTAggregateTest}. */
    public static final ClassName FT_AGGREGATE_TEST = ClassName.get(FT_AGGREGATE_PKG, "FTAggregateTest");

    /** Framework {@code FTAggregateTest.AggregateScenario} nested record. */
    public static final ClassName FT_AGGREGATE_SCENARIO = FT_AGGREGATE_TEST.nestedClass("AggregateScenario");

    /** Framework {@code FTFullTextSearchTest}. */
    public static final ClassName FT_FULL_TEXT_SEARCH_TEST = ClassName.get(FT_FULLTEXT_PKG, "FTFullTextSearchTest");

    /** Framework {@code FTFullTextSearchTest.SearchScenario} nested record. */
    public static final ClassName FT_SEARCH_SCENARIO = FT_FULL_TEXT_SEARCH_TEST.nestedClass("SearchScenario");

    /** Framework {@code FTOnTheFlyFieldsTest}. */
    public static final ClassName FT_ON_THE_FLY_FIELDS_TEST = ClassName.get(FT_PROJECTION_PKG, "FTOnTheFlyFieldsTest");

    /** Framework {@code FTOnTheFlyFieldsTest.OnTheFlyScenario} nested record. */
    public static final ClassName FT_ON_THE_FLY_SCENARIO = FT_ON_THE_FLY_FIELDS_TEST.nestedClass("OnTheFlyScenario");

    /** Framework {@code FTNamedProjectionsTest}. */
    public static final ClassName FT_NAMED_PROJECTIONS_TEST
        = ClassName.get(FT_NAMED_PROJECTION_PKG, "FTNamedProjectionsTest");

    /** Framework {@code FTNamedProjectionStatementCountTest}, the Hibernate-only statement count of a projection. */
    public static final ClassName FT_NAMED_PROJECTION_STATEMENT_COUNT_TEST
        = ClassName.get(FT_NAMED_PROJECTION_PKG, "FTNamedProjectionStatementCountTest");

    /** Framework {@code FTNamedProjectionsTest.ProjectionScenario} nested record. */
    public static final ClassName FT_PROJECTION_SCENARIO = FT_NAMED_PROJECTIONS_TEST.nestedClass("ProjectionScenario");

    /** Framework {@code FTExpandTest}. */
    public static final ClassName FT_EXPAND_TEST = ClassName.get(FT_EXPAND_PKG, "FTExpandTest");

    /** Framework {@code FTCountQueryStatisticsTest}. */
    public static final ClassName FT_COUNT_QUERY_STATISTICS_TEST
        = ClassName.get(FT_COUNT_PKG, "FTCountQueryStatisticsTest");

    /** Framework {@code FTActionTest}. */
    public static final ClassName FT_ACTION_TEST = ClassName.get(FT_ACTION_PKG, "FTActionTest");

    /** Framework {@code FTActionStateGuardTest}. */
    public static final ClassName FT_ACTION_STATE_GUARD_TEST = ClassName.get(FT_ACTION_PKG, "FTActionStateGuardTest");

    /** Framework {@code ActionInvocation}. */
    public static final ClassName FT_ACTION_INVOCATION = ClassName.get(FT_ACTION_PKG, "ActionInvocation");

    /** Framework {@code ActionInvocation.ActionKind}. */
    public static final ClassName FT_ACTION_KIND = FT_ACTION_INVOCATION.nestedClass("ActionKind");

    /** Framework {@code FTObservabilityTest}. */
    public static final ClassName FT_OBSERVABILITY_TEST = ClassName.get(FT_OBSERVABILITY_PKG, "FTObservabilityTest");

    /** Framework {@code FTPatchCollectionOpsTest}. */
    public static final ClassName FT_PATCH_COLLECTION_OPS_TEST
        = ClassName.get(FT_PATCH_STRATEGY_PKG, "FTPatchCollectionOpsTest");

    /** Framework {@code FTPatchTestPreconditionTest}. */
    public static final ClassName FT_PATCH_TEST_PRECONDITION_TEST
        = ClassName.get(FT_PATCH_STRATEGY_PKG, "FTPatchTestPreconditionTest");

    /** Framework {@code FTPatchMoveCopyOpsTest}. */
    public static final ClassName FT_PATCH_MOVE_COPY_OPS_TEST
        = ClassName.get(FT_PATCH_STRATEGY_PKG, "FTPatchMoveCopyOpsTest");

    /** Framework {@code FTSplitDtoTest}. */
    public static final ClassName FT_SPLIT_DTO_TEST = ClassName.get(FT_SPLIT_DTO_PKG, "FTSplitDtoTest");

    /** Framework {@code FTCorrelationIdTest}. */
    public static final ClassName FT_CORRELATION_ID_TEST = ClassName.get(FT_OBSERVABILITY_PKG, "FTCorrelationIdTest");

    /** Framework {@code FTRelationshipLinkTest}. */
    public static final ClassName FT_RELATIONSHIP_LINK_TEST
        = ClassName.get(FT_RELATIONSHIP_LINK_PKG, "FTRelationshipLinkTest");

    /** Framework {@code FTSubResourceListTest}. */
    public static final ClassName FT_SUB_RESOURCE_LIST_TEST
        = ClassName.get(FT_RELATIONSHIP_LINK_PKG, "FTSubResourceListTest");

    /** Framework {@code FTSubResourceCountTest}. */
    public static final ClassName FT_SUB_RESOURCE_COUNT_TEST
        = ClassName.get(FT_RELATIONSHIP_LINK_PKG, "FTSubResourceCountTest");

    /** Framework {@code FTSubResourceCreateTest}. */
    public static final ClassName FT_SUB_RESOURCE_CREATE_TEST
        = ClassName.get(FT_RELATIONSHIP_LINK_PKG, "FTSubResourceCreateTest");

    /** Framework {@code FTCreateWithChildrenTest}. */
    public static final ClassName FT_CREATE_WITH_CHILDREN_TEST
        = ClassName.get(FT_RELATIONSHIP_LINK_PKG, "FTCreateWithChildrenTest");

    /** Framework {@code FTCreateWithChildrenRefusedTest}. */
    public static final ClassName FT_CREATE_WITH_CHILDREN_REFUSED_TEST
        = ClassName.get(FT_RELATIONSHIP_LINK_PKG, "FTCreateWithChildrenRefusedTest");

    /** Framework {@code FTToOneReferenceTest}. */
    public static final ClassName FT_TO_ONE_REFERENCE_TEST
        = ClassName.get(FT_RELATIONSHIP_LINK_PKG, "FTToOneReferenceTest");

    /** Framework {@code FTToOneReferenceReplaceTest}. */
    public static final ClassName FT_TO_ONE_REFERENCE_REPLACE_TEST
        = ClassName.get(FT_RELATIONSHIP_LINK_PKG, "FTToOneReferenceReplaceTest");

    /** Framework {@code FTToOneReferencePatchTest}. */
    public static final ClassName FT_TO_ONE_REFERENCE_PATCH_TEST
        = ClassName.get(FT_RELATIONSHIP_LINK_PKG, "FTToOneReferencePatchTest");

    /** Framework {@code FTSubResourceCreateListedTest}. */
    public static final ClassName FT_SUB_RESOURCE_CREATE_LISTED_TEST
        = ClassName.get(FT_RELATIONSHIP_LINK_PKG, "FTSubResourceCreateListedTest");

    /** Framework {@code FTSubResourceMissingParentTest}. */
    public static final ClassName FT_SUB_RESOURCE_MISSING_PARENT_TEST
        = ClassName.get(FT_RELATIONSHIP_LINK_PKG, "FTSubResourceMissingParentTest");

    /** Framework {@code FTInverseLinkListTest}. */
    public static final ClassName FT_INVERSE_LINK_LIST_TEST
        = ClassName.get(FT_RELATIONSHIP_LINK_PKG, "FTInverseLinkListTest");

    /** Framework {@code FTInverseLinkCountTest}. */
    public static final ClassName FT_INVERSE_LINK_COUNT_TEST
        = ClassName.get(FT_RELATIONSHIP_LINK_PKG, "FTInverseLinkCountTest");

    /** Framework {@code FTRelationshipFindLinkedTest}. */
    public static final ClassName FT_RELATIONSHIP_FIND_LINKED_TEST
        = ClassName.get(FT_RELATIONSHIP_LINK_PKG, "FTRelationshipFindLinkedTest");

    /** Framework {@code FTRelationshipTraversalTest}. */
    public static final ClassName FT_RELATIONSHIP_TRAVERSAL_TEST
        = ClassName.get(FT_RELATIONSHIP_TRAVERSAL_PKG, "FTRelationshipTraversalTest");

    /** Framework {@code FTRelationshipTraversalTest.TraversalScenario}. */
    public static final ClassName FT_TRAVERSAL_SCENARIO
        = FT_RELATIONSHIP_TRAVERSAL_TEST.nestedClass("TraversalScenario");

    /** Framework {@code FTRelationshipPatchTest}. */
    public static final ClassName FT_RELATIONSHIP_PATCH_TEST
        = ClassName.get(FT_RELATIONSHIP_PATCH_PKG, "FTRelationshipPatchTest");

    /** Framework {@code RepositoryFindByIdTest}. */
    public static final ClassName REPOSITORY_FIND_BY_ID_TEST
        = ClassName.get(IT_DATA_READABLE_PKG, "RepositoryFindByIdTest");

    /** Framework {@code RepositoryExistsByIdTest}. */
    public static final ClassName REPOSITORY_EXISTS_BY_ID_TEST
        = ClassName.get(IT_DATA_READABLE_PKG, "RepositoryExistsByIdTest");

    /** Framework {@code RepositorySaveTest}. */
    public static final ClassName REPOSITORY_SAVE_TEST = ClassName.get(IT_DATA_WRITABLE_PKG, "RepositorySaveTest");

    /** Framework {@code RepositoryUpdateByIdTest}. */
    public static final ClassName REPOSITORY_UPDATE_BY_ID_TEST
        = ClassName.get(IT_DATA_WRITABLE_PKG, "RepositoryUpdateByIdTest");

    /** Framework {@code RepositoryDeleteByIdTest}. */
    public static final ClassName REPOSITORY_DELETE_BY_ID_TEST
        = ClassName.get(IT_DATA_WRITABLE_PKG, "RepositoryDeleteByIdTest");

    /** Framework infrastructure {@code RepositoryFindById} (readable data port). */
    public static final ClassName REPOSITORY_FIND_BY_ID = ClassName.get(INFRA_DATA_READABLE_PKG, "RepositoryFindById");

    /** Framework infrastructure {@code RepositoryExistsById} (readable data port). */
    public static final ClassName REPOSITORY_EXISTS_BY_ID
        = ClassName.get(INFRA_DATA_READABLE_PKG, "RepositoryExistsById");

    /** Framework infrastructure {@code RepositorySave} (writable data port). */
    public static final ClassName REPOSITORY_SAVE = ClassName.get(INFRA_DATA_WRITABLE_PKG, "RepositorySave");

    /** Framework infrastructure {@code RepositoryDeleteById} (writable data port). */
    public static final ClassName REPOSITORY_DELETE_BY_ID
        = ClassName.get(INFRA_DATA_WRITABLE_PKG, "RepositoryDeleteById");

    /** Jakarta Persistence {@code EntityManager}. */
    public static final ClassName ENTITY_MANAGER = ClassName.get(JAKARTA_PERSISTENCE_PKG, "EntityManager");

    /** Jakarta Persistence {@code @PersistenceContext}. */
    public static final ClassName PERSISTENCE_CONTEXT = ClassName.get(JAKARTA_PERSISTENCE_PKG, "PersistenceContext");

    /** Jakarta Persistence {@code @Column}. */
    public static final ClassName JPA_COLUMN = ClassName.get(JAKARTA_PERSISTENCE_PKG, "Column");

    /** Jakarta Persistence {@code @Lob}. */
    public static final ClassName JPA_LOB = ClassName.get(JAKARTA_PERSISTENCE_PKG, "Lob");

    /** JSpecify {@code @Nullable}. */
    public static final ClassName NULLABLE = ClassName.get("org.jspecify.annotations", "Nullable");

    /**
     * Framework {@code ErrorResponseAutoConfig} — supplies the {@code ControllerExceptionHandler} together with its
     * {@code ValidationProblemDetailFactory} dependency, imported into the persistence slice so the app's explicitly
     * {@code @Import}-ed advice can resolve inside a {@code @DataJpaTest} that otherwise disables web auto-config.
     */
    public static final ClassName ERROR_RESPONSE_AUTO_CONFIG
        = ClassName.get("dev.daymor.ultimanexus.jvm.configuration.spring.web.mvc.exception", "ErrorResponseAutoConfig");

    /**
     * Framework {@code ValidationProblemDetailFactory} — the constructor dependency every framework-backed
     * {@code @RestControllerAdvice} inherits. A {@code @WebMvcTest} slice unconditionally loads any
     * {@code @ControllerAdvice} found in the application's scan base, so the slice supplies this as a
     * {@code @MockitoBean} to let that advice resolve without pulling in the full exception-handling configuration.
     */
    public static final ClassName VALIDATION_PROBLEM_DETAIL_FACTORY = ClassName
        .get("dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception", "ValidationProblemDetailFactory");

    /** Framework infrastructure Spring tenancy package. */
    public static final String INFRA_TENANCY_PKG = "dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy";

    /**
     * Framework {@code TenancyDataJpaTestConfig} — wires the per-thread {@code TenantContext} and the Hibernate tenant
     * resolver into a persistence slice so a tenant-scoped entity's {@code @DataJpaTest} can build its multi-tenant
     * {@code SessionFactory}.
     */
    public static final ClassName TENANCY_DATA_JPA_TEST_CONFIG
        = ClassName.get(INFRA_TENANCY_PKG, "TenancyDataJpaTestConfig");

    /** Framework {@code TenantContext} — autowired into a tenant-scoped slice to bind a fixed test tenant. */
    public static final ClassName TENANT_CONTEXT
        = ClassName.get("dev.daymor.ultimanexus.jvm.application.contract.tenancy", "TenantContext");

    /** Framework {@code MvcControllerAggregateTest}. */
    public static final ClassName MVC_AGGREGATE_TEST
        = ClassName.get(IT_WEB_MVC_READABLE_PKG, "MvcControllerAggregateTest");

    private SpringTestClassNames() {

        // Not instantiable
    }
}

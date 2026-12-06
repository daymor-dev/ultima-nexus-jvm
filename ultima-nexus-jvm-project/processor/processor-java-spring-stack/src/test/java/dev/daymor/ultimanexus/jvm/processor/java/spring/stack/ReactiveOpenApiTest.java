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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.EnumSet;
import java.util.Set;
import java.util.regex.Pattern;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.BulkStrategy;
import dev.daymor.ultimanexus.jvm.processor.common.DtoContext;
import dev.daymor.ultimanexus.jvm.processor.common.DtoTypology;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkSafetyPolicies;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiInfoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiMetaConfig;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiSecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.common.ratelimit.RateLimitConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ReactiveOpenApi}: the OpenAPI matrix and the {@code @ApiMeta} declarations a generated
 * reactive controller carries, which the blocking controller already carried and the reactive one did not.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveOpenApiTest {

    /** The reactive deprecation marker, which no servlet type may stand in for. */
    private static final String REACTIVE_MARKER
        = "dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.deprecation";

    /** The package of the showcase entity. */
    private static final String PACKAGE = "com.example";

    /** The matrix annotation. */
    private static final String API_RESPONSES = "@ApiResponses";

    /** The read, page, count, save, update, patch and delete handlers. */
    private static final int EXPECTED_MATRICES = 7;

    /** The tail of the reactive marker import. */
    private static final String IDEMPOTENT_IMPORT_TAIL = ".Idempotent;";

    /** The servlet idempotency package no reactive controller may reference. */
    private static final String MVC_IDEMPOTENCY = "web.mvc.idempotency";

    /** The marker annotation. */
    private static final String IDEMPOTENT_MARKER = "@Idempotent";

    /** The import keyword the assertions prefix a type with. */
    private static final String IMPORT = "import ";

    /** The servlet package no reactive controller may reference. */
    private static final String SERVLET_PACKAGE = ".web.mvc.";

    /** The reactive REST package holding the {@code @Idempotent} marker. */
    private static final String REACTIVE_REST_PACKAGE = "dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.rest";

    /** The single-entity writes of a generated reactive controller: save, update, patch and delete. */
    private static final int SINGLE_WRITES = 4;

    @Test
    void shouldTagTheControllerWithTheEntityWhenNothingNamesAnotherTag() {

        final String code = woven(ApiMetaConfig.disabled());

        assertThat(collapsed(code)).contains("@Tag(name = \"Account\")");
    }

    @Test
    void shouldDocumentTheStatusMatrixOfEverySingleEntityHandler() {

        final String code = collapsed(woven(ApiMetaConfig.disabled()));

        assertThat(code.split(API_RESPONSES, -1)).as("one matrix per handler: read, page, count and the four writes")
            .hasSize(EXPECTED_MATRICES + 1);
        assertThat(code).contains("responseCode = \"404\"").contains("responseCode = \"422\"");
    }

    @Test
    void shouldDelegateEachHandlerToTheMixinSoTheMappingIsInherited() {

        final String code = collapsed(woven(ApiMetaConfig.disabled()));

        assertThat(code).contains("return ReactiveControllerFindById.super.findById(id);")
            .contains("return ReactiveControllerSave.super.save(body);")
            .contains("return ReactiveControllerDeleteById.super.deleteById(id, ifMatch, ifUnmodifiedSince);")
            .doesNotContain("@GetMapping")
            .doesNotContain("@DeleteMapping");
    }

    @Test
    void shouldCarryTheSummaryDescriptionAndTagOfApiMeta() {

        final String code = collapsed(woven(apiMeta(1, false, false)));

        assertThat(code).contains("@Tag(name = \"Billing\")")
            .contains("summary = \"Manage accounts\"")
            .contains("description = \"Accounts of the ledger.\"");
    }

    @Test
    void shouldStampTheNativeApiVersionOnTheClassMapping() {

        final String code = collapsed(woven(apiMeta(2, false, false)));

        assertThat(code).contains("@RequestMapping(value = \"/accounts\", version = \"2\")");
    }

    @Test
    void shouldKeepTheUnversionedMappingAtTheBaselineVersion() {

        final String code = collapsed(woven(apiMeta(1, false, false)));

        assertThat(code).contains("@RequestMapping(\"/accounts\")").doesNotContain("version =");
    }

    @Test
    void shouldMarkDeprecatedEntityWithTheReactiveMarkerAndTheSpecFlag() {

        final String code = collapsed(woven(apiMeta(1, false, true)));

        assertThat(code)
            .contains("@DeprecatedApi(deprecatedSince = \"2026-06-01\", sunsetAt = \"2026-12-31\", "
                + "replacedBy = \"https://api.example.com/v3/accounts\")")
            .contains(IMPORT + REACTIVE_MARKER + ".DeprecatedApi;")
            .contains("deprecated = true");
    }

    @Test
    void shouldStampTheReactiveMarkerOnTheBulkWritesOfAnIdempotentEntity() {

        final BulkConfig bulk = new BulkConfig(EnumSet.of(BulkOperation.SAVE_ALL, BulkOperation.DELETE_ALL_BY_ID),
            BulkStrategy.ALL_OR_NOTHING, -1, -1, BulkSafetyPolicies.inheritAll(), true, false);
        final String code = collapsed(new ReactiveControllerClassGenerator(entity(apiMeta(1, true, false)),
            ReactiveControllerFixtures.PROCESSOR_NAME,
            new ReactiveControllerClassGenerator.ReadSurfaces(true, false, false))
            .withBulk(bulk, ApiSecurityConfig.DISABLED, ApiInfoConfig.DISABLED)
            .generate()
            .toString());

        assertThat(code).contains(IMPORT + REACTIVE_REST_PACKAGE + IDEMPOTENT_IMPORT_TAIL)
            .doesNotContain(MVC_IDEMPOTENCY);
        assertThat(occurrences(code, IDEMPOTENT_MARKER)).as("four single writes and two bulk writes")
            .isEqualTo(SINGLE_WRITES + 2);
    }

    @Test
    void shouldStampTheReactiveMarkerAndDocumentTheKeyOnSingleWritesOfAnIdempotentEntity() {

        final String code = collapsed(woven(apiMeta(1, true, false)));

        assertThat(code).contains("name = \"Idempotency-Key\"")
            .contains(IMPORT + REACTIVE_REST_PACKAGE + IDEMPOTENT_IMPORT_TAIL)
            .doesNotContain(MVC_IDEMPOTENCY);
        assertThat(occurrences(code, IDEMPOTENT_MARKER)).as("one marker per single write: save, update, patch, delete")
            .isEqualTo(SINGLE_WRITES);
    }

    @Test
    void shouldStampNoMarkerAndDocumentNoKeyWhenTheEntityIsNotIdempotent() {

        final String code = collapsed(woven(apiMeta(1, false, false)));

        assertThat(code).doesNotContain("Idempotency-Key").doesNotContain("Idempotent");
    }

    @Test
    void shouldReferenceNoServletTypeWhenWeavingTheReactiveController() {

        final String code = woven(apiMeta(2, true, true));

        assertThat(code).doesNotContain(SERVLET_PACKAGE).doesNotContain("jakarta.servlet");
    }

    @Test
    void shouldBindThePageQueryToTheStoredEntityWhateverTheDtoTopology() {

        final ClassName request = ClassName.get(PACKAGE, "AccountRequest");
        final ClassName response = ClassName.get(PACKAGE, "AccountResponse");
        final DtoTypology split = DtoTypology.split(request, response, null, ClassName.get(PACKAGE, "Account"),
            ClassName.get(PACKAGE, "AccountDtoMapper"), ClassName.get(PACKAGE, "AccountEntityMapper"));
        final EntityMetadata entity = ReactiveControllerFixtures.metadata(split, DtoContext.DEFAULT,
            RateLimitConfig.disabled(), PersistenceFlags.NONE, ApiMetaConfig.disabled());

        final String code
            = collapsed(new ReactiveControllerClassGenerator(entity, ReactiveControllerFixtures.PROCESSOR_NAME,
                new ReactiveControllerClassGenerator.ReadSurfaces(true, false, false))
                .withBulk(BulkConfig.disabled(), ApiSecurityConfig.DISABLED, ApiInfoConfig.DISABLED)
                .generate()
                .toString());

        assertThat(code).contains("findAllPaged(final FindAllQuery<AccountEntity> query)")
            .contains("Mono<ResponseEntity<Page<AccountResponse>>> findAllPaged(");
    }

    @Test
    void shouldLeaveTheControllerUntouchedWhenTheApplicationDeclaresNoOpenApiBlock() {

        final EntityMetadata entity = entity(ApiMetaConfig.disabled());
        final String code = new ReactiveControllerClassGenerator(entity, ReactiveControllerFixtures.PROCESSOR_NAME,
            new ReactiveControllerClassGenerator.ReadSurfaces(true, false, false)).generate().toString();

        assertThat(code).doesNotContain("@Tag").doesNotContain(API_RESPONSES);
    }

    private static ApiMetaConfig apiMeta(final int version, final boolean idempotent, final boolean deprecated) {

        final ApiMetaConfig.Deprecation deprecation;

        if (deprecated) {

            deprecation = new ApiMetaConfig.Deprecation(true, "2026-06-01", "2026-12-31",
                "https://api.example.com/v3/accounts");
        } else {

            deprecation = ApiMetaConfig.Deprecation.NONE;
        }
        return new ApiMetaConfig(true, "Manage accounts", "Accounts of the ledger.", Set.of("Billing"),
            new ApiMetaConfig.Versioning(version, idempotent), deprecation, ApiMetaConfig.ContentTypes.DEFAULTS);
    }

    private static EntityMetadata entity(final ApiMetaConfig apiMeta) {

        return ReactiveControllerFixtures.metadata(DtoTypology.SAME, DtoContext.DEFAULT, RateLimitConfig.disabled(),
            PersistenceFlags.NONE, apiMeta);
    }

    private static String woven(final ApiMetaConfig apiMeta) {

        return new ReactiveControllerClassGenerator(entity(apiMeta), ReactiveControllerFixtures.PROCESSOR_NAME,
            new ReactiveControllerClassGenerator.ReadSurfaces(true, false, false))
            .withBulk(BulkConfig.disabled(), ApiSecurityConfig.DISABLED, ApiInfoConfig.DISABLED)
            .generate()
            .toString();
    }

    private static int occurrences(final String code, final String needle) {

        return code.split(Pattern.quote(needle), -1).length - 1;
    }

    private static String collapsed(final String code) {

        return code.replaceAll("\\s+", " ").replace("( ", "(").replace(" )", ")");
    }
}

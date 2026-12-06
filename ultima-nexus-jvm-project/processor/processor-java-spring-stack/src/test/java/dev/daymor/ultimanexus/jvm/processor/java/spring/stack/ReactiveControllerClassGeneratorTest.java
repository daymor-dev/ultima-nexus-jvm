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

import java.util.List;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.DtoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.DtoContext;
import dev.daymor.ultimanexus.jvm.processor.common.DtoNamingConfig;
import dev.daymor.ultimanexus.jvm.processor.common.DtoTypology;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.ValidationGroupsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CachedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.event.EventsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.logging.LoggedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.observability.ObservedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.ratelimit.RateLimitConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ReactiveControllerClassGenerator}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings("PMD.TooManyMethods")
class ReactiveControllerClassGeneratorTest {

    /** The RFC 9110 write precondition every generated PATCH and DELETE evaluates. */
    private static final String WRITE_PRECONDITION
        = "WritePreconditions.passes(ifMatch, snapshot.version(), ifUnmodifiedSince, snapshot.lastModifiedAt())";

    /** Source package of the showcase entity. */
    private static final String PACKAGE_NAME = "com.example";

    /** Source simple name of the showcase entity. */
    private static final String ENTITY_NAME = "Account";

    /** The save superinterface a collapsed topology binds. */
    private static final String COLLAPSED_SAVE
        = "ReactiveControllerSave<UUID, AccountEntity, AccountEntity, " + "AccountEntity>";

    /** The count superinterface binding the entity's typed filter record. */
    private static final String COUNT_CONTROLLER = "ReactiveControllerCountFiltered<AccountFilterRequest, UUID>";

    /** The aggregate superinterface binding the entity's typed aggregate and filter records. */
    private static final String AGGREGATE_CONTROLLER
        = "ReactiveControllerAggregateFiltered<AccountFilterRequest, AccountAggregateRequest, UUID>";

    /** The mapper body a collapsed topology emits. */
    private static final String IDENTITY_BODY = "return Function.identity();";

    /** Canonical processor name written to {@code @Generated}. */
    private static final String PROCESSOR_NAME = "test.Processor";

    /** The grouped request-body parameter the re-declared write handlers bind. */
    private static final String GROUPED_BODY = "@Validated(OnCreate.class) @RequestBody final AccountRequest body";

    /** The validation group the grouped showcase entity declares. */
    private static final String ON_CREATE = "com.example.groups.OnCreate";

    /** The version hook a versioned entity's controller declares. */
    private static final String VERSION_OF
        = "public Long versionOf(final AccountEntity model) { return model.getVersion(); }";

    /** The call token of the version hook. */
    private static final String VERSION_OF_CALL = "versionOf(";

    @Test
    void shouldImplementReactiveControllerInterfacesWhenGenerating() {

        final String code = generate();

        assertThat(code).as("class").contains("class AccountController");
        assertThat(code).as("stereotype").contains("@RestController");
        assertThat(code).as("request mapping").contains("@RequestMapping(\"/accounts\")");
        assertThat(code).as("save controller").contains(COLLAPSED_SAVE);
        assertThat(code).as("find-by-id controller")
            .contains("ReactiveControllerFindById<UUID, AccountEntity, AccountEntity>");
        assertThat(code).as("delete controller").contains("ReactiveControllerDeleteById<UUID>");
        assertThat(code).as("patch controller")
            .contains("ReactiveControllerPatchById<UUID, AccountEntity, AccountEntity>");
        assertThat(code).as("find-all serves the page envelope, not a bare element stream")
            .contains("ReactiveControllerFindAllPaged<UUID, AccountEntity, AccountEntity>")
            .doesNotContain("ReactiveControllerFindAll<");
        assertThat(code).as("count controller").contains(COUNT_CONTROLLER);
    }

    @Test
    void shouldBindTheTypedFilterRecordOnCountWhenTheEntityIsCountable() {

        final String code = new ReactiveControllerClassGenerator(metadata(), PROCESSOR_NAME,
            new ReactiveControllerClassGenerator.ReadSurfaces(true, true, false)).generate().toString();

        assertThat(code).as("/count binds the same filter record as the page, so a filter narrows the count")
            .contains(COUNT_CONTROLLER)
            .contains("ReactiveInputPortCountFiltered<UUID> getReactiveInputPortCountFiltered()")
            .doesNotContain("ReactiveControllerCountFiltered<UUID>");
    }

    @Test
    void shouldBindAggregateAndFilterRecordsWhenAggregateSurfaceEnabled() {

        final String code = new ReactiveControllerClassGenerator(metadata(), PROCESSOR_NAME,
            new ReactiveControllerClassGenerator.ReadSurfaces(true, true, true)).generate().toString();

        assertThat(code).as("/aggregate binds the typed aggregate record beside the page's filter record")
            .contains(AGGREGATE_CONTROLLER)
            .contains("ReactiveInputPortAggregateFiltered<UUID> getReactiveInputPortAggregateFiltered()");
    }

    @Test
    void shouldOmitAggregateSurfaceWhenAggregateSurfaceDisabled() {

        final String code = new ReactiveControllerClassGenerator(metadata(), PROCESSOR_NAME,
            new ReactiveControllerClassGenerator.ReadSurfaces(true, true, false)).generate().toString();

        assertThat(code).as("no aggregate surface is exposed").doesNotContain("Aggregate");
    }

    @Test
    void shouldOmitTheCountSurfaceWhenTheEntityIsNotCountable() {

        final String code = new ReactiveControllerClassGenerator(metadata(), PROCESSOR_NAME,
            new ReactiveControllerClassGenerator.ReadSurfaces(false, false, false)).generate().toString();

        assertThat(code).as("no count surface is exposed")
            .doesNotContain("ReactiveControllerCountFiltered")
            .doesNotContain("getReactiveInputPortCountFiltered");
    }

    @Test
    void shouldQualifyThePerEntityPatchParserWhenGenerating() {

        final String code = generate();

        assertThat(code).as("every patch-enabled entity contributes a parser bean, so the injection names one")
            .contains("@Qualifier(\"accountMergeDtoPatchParser\")")
            .contains("MergeDtoPatchParser<?> mergeDtoPatchParser");
        assertThat(code).as("and the per-entity applier is injected").contains("AccountPatchApplier patchApplier");
    }

    @Test
    void shouldSupplyServiceAndIdentityMappersWhenNoDtoTopologyIsDeclared() {

        final String code = generate();

        assertThat(code).as("injects service").contains("AccountService service");
        assertThat(code).as("input-port accessor")
            .contains("ReactiveInputPortSave<UUID, AccountEntity> getReactiveInputPortSave()");
        assertThat(code).as("returns the service").contains("return service;");
        assertThat(code).as("identity request mapper")
            .contains("Function<AccountEntity, AccountEntity> saveRequestMapper()");
        assertThat(code).as("identity body").contains(IDENTITY_BODY);
    }

    @Test
    void shouldBindTheTypedFilterRecordWhenTheEntityIsFilterable() {

        final String code = new ReactiveControllerClassGenerator(metadata(), PROCESSOR_NAME,
            new ReactiveControllerClassGenerator.ReadSurfaces(true, true, false)).generate().toString();

        assertThat(code).as("a filterable entity narrows the page through its generated filter record")
            .contains("ReactiveControllerFindAllFiltered<AccountFilterRequest, UUID, AccountEntity, AccountEntity>")
            .doesNotContain("ReactiveControllerFindAllPaged<");
    }

    @Test
    void shouldBindTheRequestAndResponseRecordsWhenTheEntityDeclaresSplitDtos() {

        final String code = new ReactiveControllerClassGenerator(splitMetadata(), PROCESSOR_NAME,
            new ReactiveControllerClassGenerator.ReadSurfaces(true, false, false)).generate().toString();

        assertThat(code)
            .as("the request record carries the entity's Bean Validation constraints, so it is what is bound")
            .contains("ReactiveControllerSave<UUID, AccountRequest, AccountEntity, AccountResponse>")
            .doesNotContain(COLLAPSED_SAVE);
        // Two hops: the DTO mapper reaches the application-layer domain type, the entity mapper reaches
        // the stored entity the reactive input port is parameterised on. One reference would not typecheck.
        assertThat(code).as("the mappers compose the DTO and entity mappers rather than being identities")
            .contains("Function<AccountRequest, AccountEntity> saveRequestMapper()")
            .contains("return body -> entityMapper.toEntity(dtoMapper.toDomain(body));")
            .contains("Function<AccountEntity, AccountResponse> saveResponseMapper()")
            .contains("return stored -> dtoMapper.toResponse(entityMapper.toDomain(stored));")
            .doesNotContain(IDENTITY_BODY);
        assertThat(code).as("both mappers are constructor-injected like the service")
            .contains("AccountDtoMapper dtoMapper")
            .contains("this.dtoMapper = dtoMapper;")
            .contains("AccountEntityMapper entityMapper")
            .contains("this.entityMapper = entityMapper;");
    }

    @Test
    void shouldReturnTheResponseRecordFromEveryReadSurfaceOfSplitDtos() {

        final String code = new ReactiveControllerClassGenerator(splitMetadata(), PROCESSOR_NAME,
            new ReactiveControllerClassGenerator.ReadSurfaces(true, true, false)).generate().toString();

        assertThat(code).as("a read surface must not leak the entity when a response record exists")
            .contains("ReactiveControllerFindById<UUID, AccountEntity, AccountResponse>")
            .contains("ReactiveControllerFindAllFiltered<AccountFilterRequest, UUID, AccountEntity, AccountResponse>");
    }

    @Test
    void shouldRedeclareWriteHandlersWithGroupedValidatedBodyWhenTheEntityDeclaresValidationGroups() {

        final EntityMetadata grouped = metadata(splitTypology(), groupsContext(List.of(ON_CREATE)));

        final String code = collapseWhitespace(new ReactiveControllerClassGenerator(grouped, PROCESSOR_NAME,
            new ReactiveControllerClassGenerator.ReadSurfaces(true, false, false)).generate().toString());

        assertThat(code).as("the groups travel with the request body, where the body resolver reads them")
            .contains("import com.example.groups.OnCreate;")
            .contains("import org.springframework.validation.annotation.Validated;")
            .contains("public Mono<ResponseEntity<AccountResponse>> save(")
            .contains("@Validated({OnCreate.class, RequiredOnCreate.class}) @RequestBody final AccountRequest body)")
            .contains("return ReactiveControllerSave.super.save(body);")
            .contains("public Mono<ResponseEntity<AccountResponse>> updateById(@PathVariable(\"id\") final UUID id, "
                + GROUPED_BODY
                + ", @RequestHeader(value = HttpHeaders.IF_MATCH, required = false) @Nullable final String ifMatch, "
                + "@RequestHeader(value = HttpHeaders.IF_UNMODIFIED_SINCE, required = false) "
                + "@Nullable final String ifUnmodifiedSince)")
            .contains("return ReactiveControllerUpdateById.super.updateById(id, body, ifMatch, ifUnmodifiedSince);")
            .doesNotContain("@Valid ");
    }

    @Test
    void shouldInheritTheWriteHandlersWhenTheEntityDeclaresNoValidationGroups() {

        final EntityMetadata ungrouped = metadata(splitTypology(), DtoContext.DEFAULT);

        final String code = new ReactiveControllerClassGenerator(ungrouped, PROCESSOR_NAME,
            new ReactiveControllerClassGenerator.ReadSurfaces(true, false, false)).generate().toString();

        assertThat(code).as("the framework defaults already validate an ungrouped body")
            .doesNotContain(".super.save(")
            .doesNotContain(".super.updateById(")
            .doesNotContain("@Validated");
    }

    @Test
    void shouldPublishAndCheckTheVersionWhenTheEntityIsVersioned() {

        final EntityMetadata versioned = ReactiveControllerFixtures.metadata(splitTypology(), DtoContext.DEFAULT,
            RateLimitConfig.disabled(), PersistenceFlags.of(true, false, false));

        final String code = collapseWhitespace(new ReactiveControllerClassGenerator(versioned, PROCESSOR_NAME,
            new ReactiveControllerClassGenerator.ReadSurfaces(true, false, false)).generate().toString());

        assertThat(code).as("the version is the ETag of a read and of a write")
            .contains(VERSION_OF)
            .contains("public Long writtenVersionOf(final AccountEntity model) { return model.getVersion(); }");
        assertThat(code).as("the version a caller read travels with the write")
            .contains("public AccountEntity withExpectedVersion(final AccountEntity model, final long version) {")
            .contains("return model.toBuilder().version(version).build();");
    }

    @Test
    void shouldPublishTheLastModifiedInstantWhenTheEntityIsAuditable() {

        final String code = collapseWhitespace(generateWith(PersistenceFlags.of(false, true, false)));

        assertThat(code).as("the stamped instant is the Last-Modified of a read and of a write")
            .contains("public Instant lastModifiedOf(final AccountEntity model) { return model.getLastModifiedAt(); }")
            .contains("public Instant writtenLastModifiedOf(final AccountEntity model) {"
                + " return model.getLastModifiedAt(); }");
        assertThat(code).as("an entity with no version names none").doesNotContain(VERSION_OF_CALL);
    }

    // RFC 9110 sections 13.1.4 and 13.2.2: PATCH and DELETE share one precondition, If-Match first, the date only
    // when If-Match is absent.
    @Test
    void shouldEvaluateTheWritePreconditionAgainstTheLoadedInstantWhenEntityIsAuditable() {

        final String code = collapseWhitespace(generateWith(PersistenceFlags.of(false, true, false)));

        assertThat(code).contains("snapshot -> " + WRITE_PRECONDITION)
            .doesNotContain("ifUnmodifiedSincePasses(")
            .doesNotContain("ifMatchPasses(");
    }

    @Test
    void shouldOverrideTheSharedPreconditionOnceWhenTheControllerPatchesAndDeletes() {

        final String code = collapseWhitespace(generateWith(PersistenceFlags.of(true, true, false)));

        assertThat(code).as("PATCH and DELETE inherit one hook, so one override covers both")
            .containsOnlyOnce("public Predicate<VersionSnapshot> buildPrecondition(");
    }

    @Test
    void shouldEvaluateTheSameWritePreconditionWhenEntityIsVersionedAndNotAuditable() {

        final String code = collapseWhitespace(generateWith(PersistenceFlags.of(true, false, false)));

        assertThat(code).contains(WRITE_PRECONDITION).doesNotContain("lastModifiedOf(");
    }

    @Test
    void shouldPublishBothValidatorsWhenTheEntityIsVersionedAndAuditable() {

        final String code = collapseWhitespace(generateWith(PersistenceFlags.of(true, true, false)));

        assertThat(code).contains(VERSION_OF)
            .contains("public Instant lastModifiedOf(final AccountEntity model)")
            .contains(WRITE_PRECONDITION);
    }

    @Test
    void shouldCarryNoVersionHooksWhenTheEntityIsNotVersioned() {

        final String code = new ReactiveControllerClassGenerator(metadata(splitTypology()), PROCESSOR_NAME,
            new ReactiveControllerClassGenerator.ReadSurfaces(true, false, false)).generate().toString();

        assertThat(code).doesNotContain(VERSION_OF_CALL).doesNotContain("withExpectedVersion(");
    }

    private static String generateWith(final PersistenceFlags flags) {

        final EntityMetadata entity = ReactiveControllerFixtures.metadata(splitTypology(), DtoContext.DEFAULT,
            RateLimitConfig.disabled(), flags);

        return new ReactiveControllerClassGenerator(entity, PROCESSOR_NAME,
            new ReactiveControllerClassGenerator.ReadSurfaces(true, false, false)).generate().toString();
    }

    private static EntityMetadata splitMetadata() {

        return metadata(splitTypology());
    }

    private static DtoTypology splitTypology() {

        return DtoTypology.split(ClassName.get(PACKAGE_NAME, "AccountRequest"),
            ClassName.get(PACKAGE_NAME, "AccountResponse"), null, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
            ClassName.get(PACKAGE_NAME, "AccountDtoMapper"), ClassName.get(PACKAGE_NAME, "AccountEntityMapper"));
    }

    // JavaPoet wraps a long parameter list at an arbitrary column, so signatures are compared on one line.
    private static String collapseWhitespace(final String code) {

        return code.replaceAll("\\s+", " ");
    }

    private static DtoContext groupsContext(final List<String> groups) {

        return new DtoContext(
            new DtoConfig(DtoConfig.Mode.SPLIT, DtoConfig.UserSuppliedClasses.NONE,
                new ValidationGroupsConfig(groups, List.of(), List.of())),
            DtoNamingConfig.DEFAULT, SecurityConfig.disabled(), ObservedConfig.disabled(), LoggedConfig.disabled(),
            CachedConfig.disabled(), EventsConfig.disabled());
    }

    private static String generate() {

        return new ReactiveControllerClassGenerator(metadata(), PROCESSOR_NAME,
            new ReactiveControllerClassGenerator.ReadSurfaces(true, false, false)).generate().toString();
    }

    private static EntityMetadata metadata() {

        return metadata(DtoTypology.SAME);
    }

    private static EntityMetadata metadata(final DtoTypology typology) {

        return metadata(typology, DtoContext.DEFAULT);
    }

    private static EntityMetadata metadata(final DtoTypology typology, final DtoContext dtoContext) {

        return ReactiveControllerFixtures.metadata(typology, dtoContext, RateLimitConfig.disabled());
    }
}

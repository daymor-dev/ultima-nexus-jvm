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

package dev.daymor.ultimanexus.jvm.processor.java.spring;

import java.util.List;
import java.util.Map;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.CsrfMode;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.CustomDependency;
import dev.daymor.ultimanexus.jvm.processor.common.DtoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.DtoContext;
import dev.daymor.ultimanexus.jvm.processor.common.DtoNamingConfig;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.ValidationGroupsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CachedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.event.EventsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.logging.LoggedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.observability.ObservedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityCorsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityPreAuthConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityRoleMatrix;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ControllerClassGenerator} verifying the
 * generated {@code @RestController} class structure.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ControllerClassGeneratorTest {

    /** Operation name constant for save. */
    private static final String OP_SAVE = "SAVE";

    /** Operation name constant for find-by-ID. */
    private static final String OP_FIND_BY_ID = "FIND_BY_ID";

    /** Expected class declaration. */
    private static final String CLASS_DECL = "public class " + GeneratorTestHelper.ENTITY_NAME + "Controller";

    /** Expected RestController annotation. */
    private static final String REST_CONTROLLER_ANNOTATION = "@RestController";

    /** Expected MVC controller save fragment. */
    private static final String MVC_SAVE = "MvcControllerSave<";

    /** Expected MVC controller find-by-ID fragment. */
    private static final String MVC_FIND_BY_ID = "MvcControllerFindById<";

    /** Custom base interface name used by multiple nested tests. */
    private static final String BASE_INTERFACE = "CompanyController";

    /** Signature fragment shared by the per-method security override assertions. */
    private static final String SAVE_OVERRIDE_SIGNATURE = "public ResponseEntity<?> save(";

    /** Role name reused across security tests. */
    private static final String ADMIN_ROLE = "ADMIN";

    /** Grouped request-body parameter prefix emitted for an entity declaring {@code OnCreate}. */
    private static final String GROUPED_BODY = "@Validated(OnCreate.class) @RequestBody final ";

    /** Grouped request-body parameter prefix of a create that also validates its required fields. */
    private static final String GROUPED_CREATE_BODY
        = "@Validated({OnCreate.class, RequiredOnCreate.class}) @RequestBody final ";

    /** Delegation statement of a re-declared save handler. */
    private static final String SAVE_DELEGATION = "return MvcControllerSave.super.save(body);";

    /** Short-form Spring {@code @Validated} annotation name. */
    private static final String VALIDATED = "@Validated";

    /** Validation-group FQN used by the validation-group tests. */
    private static final String ON_CREATE_GROUP = "com.example.groups.OnCreate";

    /** Short-form annotation name asserted absent on URL-authorised controllers. */
    private static final String PRE_AUTHORIZE_SHORT = "PreAuthorize";

    private static String generate(final EntityMetadata meta) {

        return generate(meta, false);
    }

    private static String generate(final EntityMetadata meta, final boolean filterEnabled) {

        final JavaFile file
            = new ControllerClassGenerator(meta, GeneratorTestHelper.PROCESSOR_NAME, filterEnabled).generate();
        return file.toString();
    }

    // JavaPoet wraps a long parameter list at an arbitrary column, so signatures are compared on one line.
    private static String collapseWhitespace(final String code) {

        return code.replaceAll("\\s+", " ");
    }

    private static DtoContext groupsContext(final List<String> everyWrite) {

        return groupsContext(new ValidationGroupsConfig(everyWrite, List.of(), List.of()));
    }

    private static DtoContext groupsContext(final ValidationGroupsConfig groups) {

        return new DtoContext(new DtoConfig(DtoConfig.Mode.SPLIT, DtoConfig.UserSuppliedClasses.NONE, groups),
            DtoNamingConfig.DEFAULT, SecurityConfig.disabled(), ObservedConfig.disabled(), LoggedConfig.disabled(),
            CachedConfig.disabled(), EventsConfig.disabled());
    }

    private static List<String> bodyAnnotations(final TypeSpec controller, final String methodName) {

        final MethodSpec method = controller.methodSpecs.stream()
            .filter(candidate -> methodName.equals(candidate.name))
            .findFirst()
            .orElseThrow();
        return method.parameters.stream()
            .filter(parameter -> WriteOverrideParameters.BODY_PARAM.equals(parameter.name))
            .findFirst()
            .orElseThrow().annotations.stream()
            .map(AnnotationSpec::toString)
            .toList();
    }

    @Nested
    class PerOperationValidationGroupsTests {

        /** Group only a create is validated against. */
        private static final String ON_LAUNCH = "com.example.groups.OnLaunch";

        /** Group only a replacement is validated against. */
        private static final String ON_REVISE = "com.example.groups.OnRevise";

        /** Group every write is validated against. */
        private static final String DRAFT = "com.example.groups.Draft";

        /** Rendered fully qualified Spring {@code @Validated} opening. */
        private static final String VALIDATED_FQN = "@org.springframework.validation.annotation.Validated({";

        /** Rendered fully qualified {@code @RequestBody}. */
        private static final String REQUEST_BODY_FQN = "@org.springframework.web.bind.annotation.RequestBody";

        /** Rendered class-literal suffix closing the group list. */
        private static final String LAST = ".class})";

        /** Rendered class-literal suffix followed by a list separator. */
        private static final String NEXT = ".class, ";

        private TypeSpec generateController(final ValidationGroupsConfig groups) {

            final EntityMetadata meta
                = GeneratorTestHelper.metadataWithOpsAndDtoContext(CrudOperationSet.all(), groupsContext(groups));
            return new ControllerClassGenerator(meta, GeneratorTestHelper.PROCESSOR_NAME, false).generate().typeSpec;
        }

        @Test
        void shouldBindEveryWriteThenRequiredOnCreateThenCreateGroupsOnSave() {

            // Arrange
            final ValidationGroupsConfig groups
                = new ValidationGroupsConfig(List.of(DRAFT), List.of(ON_LAUNCH), List.of(ON_REVISE));

            // Act
            final TypeSpec controller = generateController(groups);

            // Assert
            assertThat(bodyAnnotations(controller, WriteOverrideMethods.SAVE_METHOD)).containsExactly(VALIDATED_FQN
                + DRAFT
                + NEXT
                + "dev.daymor.ultimanexus.jvm.application.contract.writable.RequiredOnCreate"
                + NEXT
                + ON_LAUNCH
                + LAST, REQUEST_BODY_FQN);
        }

        @Test
        void shouldBindEveryWriteThenReplaceGroupsOnUpdateById() {

            // Arrange
            final ValidationGroupsConfig groups
                = new ValidationGroupsConfig(List.of(DRAFT), List.of(ON_LAUNCH), List.of(ON_REVISE));

            // Act
            final TypeSpec controller = generateController(groups);

            // Assert
            assertThat(bodyAnnotations(controller, WriteOverrideMethods.UPDATE_BY_ID_METHOD))
                .containsExactly(VALIDATED_FQN + DRAFT + NEXT + ON_REVISE + LAST, REQUEST_BODY_FQN);
        }

        @Test
        void shouldStampOnlyTheEveryWriteGroupsOnTheControllerClass() {

            // Arrange
            final ValidationGroupsConfig groups
                = new ValidationGroupsConfig(List.of(DRAFT), List.of(ON_LAUNCH), List.of(ON_REVISE));

            // Act
            final TypeSpec controller = generateController(groups);

            // Assert
            assertThat(controller.annotations).map(AnnotationSpec::toString)
                .contains("@org.springframework.validation.annotation.Validated(" + DRAFT + ".class)")
                .noneMatch(annotation -> annotation.contains(ON_LAUNCH) || annotation.contains(ON_REVISE));
        }

        @Test
        void shouldRedeclareTheWriteHandlersWhenOnlyPerOperationGroupsAreDeclared() {

            // Arrange
            final ValidationGroupsConfig groups
                = new ValidationGroupsConfig(List.of(), List.of(ON_LAUNCH), List.of(ON_REVISE));

            // Act
            final TypeSpec controller = generateController(groups);

            // Assert
            assertThat(bodyAnnotations(controller, WriteOverrideMethods.UPDATE_BY_ID_METHOD)).containsExactly(
                VALIDATED_FQN + "jakarta.validation.groups.Default" + NEXT + ON_REVISE + LAST, REQUEST_BODY_FQN);
        }
    }

    @Nested
    class AllOperationsTests {

        @Test
        void shouldGenerateControllerWithAllInterfaces() {

            // Arrange
            final EntityMetadata meta = GeneratorTestHelper.metadata(CrudOperationSet.all());

            // Act
            final String code = generate(meta);

            // Assert
            assertThat(code).contains(CLASS_DECL);
            assertThat(code).contains(REST_CONTROLLER_ANNOTATION);
            assertThat(code).contains("@Generated");
            assertThat(code).contains(MVC_SAVE);
            assertThat(code).contains(MVC_FIND_BY_ID);
            assertThat(code).contains("MvcControllerExistsById<");
            assertThat(code).contains("MvcControllerUpdateById<");
            assertThat(code).contains("MvcControllerPatchByIdMultiStrategy<");
            assertThat(code).contains("MvcControllerDeleteById<");
        }

        @Test
        void shouldGenerateRequestMappingWithRestPath() {

            // Arrange
            final EntityMetadata meta = GeneratorTestHelper.metadata(CrudOperationSet.all());

            // Act
            final String code = generate(meta);

            // Assert
            assertThat(code).contains("@RequestMapping(\"/companies\")");
        }

        @Test
        void shouldGenerateConstructorWithInputAdapter() {

            // Arrange
            final EntityMetadata meta = GeneratorTestHelper.metadata(CrudOperationSet.all());

            // Act
            final String code = generate(meta);

            // Assert
            assertThat(code).contains("CompanyInputAdapter companyInputAdapter");
            assertThat(code).contains("this.companyInputAdapter = companyInputAdapter");
        }

        @Test
        void shouldGenerateInputAdapterAccessors() {

            // Arrange
            final EntityMetadata meta = GeneratorTestHelper.metadata(CrudOperationSet.all());

            // Act
            final String code = generate(meta);

            // Assert
            assertThat(code).contains("getInputAdapterSave(");
            assertThat(code).contains("getInputAdapterFindById(");
            assertThat(code).contains("getInputAdapterExistsById(");
            assertThat(code).contains("getInputAdapterUpdateById(");
            assertThat(code).contains("getInputAdapterPatchById(");
            assertThat(code).contains("getInputAdapterDeleteById(");
        }
    }

    @Nested
    class SelectiveOperationsTests {

        @Test
        void shouldOnlyIncludeSaveAndFindWhenSelected() {

            // Arrange
            final EntityMetadata meta = GeneratorTestHelper.metadata(CrudOperationSet.of(OP_SAVE, OP_FIND_BY_ID));

            // Act
            final String code = generate(meta);

            // Assert
            assertThat(code).contains(MVC_SAVE);
            assertThat(code).contains(MVC_FIND_BY_ID);
            assertThat(code).doesNotContain("MvcControllerDeleteById");
            assertThat(code).doesNotContain("MvcControllerPatchByIdMultiStrategy");
        }
    }

    @Nested
    class FilterEnabledTests {

        @Test
        void shouldImplementTypedFilteredControllerWhenFilterEnabled() {

            // Arrange
            final EntityMetadata meta = GeneratorTestHelper.metadata(CrudOperationSet.all());

            // Act
            final String code = generate(meta, true);

            // Assert — controller implements the typed-record-parameterised superinterface
            // and exposes an accessor returning the typed-record-parameterised input adapter.
            assertThat(code).contains("MvcControllerFindAllFiltered<CompanyFilterRequest");
            assertThat(code).contains("InputAdapterFindAllFiltered<CompanyFilterRequest");
            assertThat(code).contains("getInputAdapterFindAllFiltered(");
        }

        @Test
        void shouldImplementUnfilteredControllerWhenFilterDisabled() {

            // Arrange
            final EntityMetadata meta = GeneratorTestHelper.metadata(CrudOperationSet.all());

            // Act
            final String code = generate(meta, false);

            // Assert
            assertThat(code).contains("MvcControllerFindAll<");
            assertThat(code).doesNotContain("MvcControllerFindAllFiltered");
            assertThat(code).doesNotContain("CompanyFilterRequest");
        }
    }

    @Nested
    class CustomBaseTypeTests {

        /** Expected class name with Impl suffix. */
        private static final String IMPL_CLASS = "CompanyControllerImpl";

        /** Custom base abstract class name. */
        private static final String BASE_CLASS = "AbstractCompanyController";

        @Test
        void shouldGenerateImplSuffixWhenBaseInterface() {

            // Arrange
            final EntityMetadata meta
                = GeneratorTestHelper.metadataWithBaseInterface(CrudOperationSet.all(), BASE_INTERFACE);

            // Act
            final String code = generate(meta);

            // Assert — Impl suffix present, standalone class name absent
            assertThat(code).contains("class " + IMPL_CLASS);
            assertThat(code).doesNotContain(CLASS_DECL + " ");
        }

        @Test
        void shouldImplementBaseInterface() {

            // Arrange
            final EntityMetadata meta
                = GeneratorTestHelper.metadataWithBaseInterface(CrudOperationSet.all(), BASE_INTERFACE);

            // Act
            final String code = generate(meta);

            // Assert
            assertThat(code).contains("implements " + BASE_INTERFACE);
        }

        @Test
        void shouldExtendBaseAbstractClass() {

            // Arrange
            final EntityMetadata meta = GeneratorTestHelper.metadataWithBaseClass(CrudOperationSet.all(), BASE_CLASS);

            // Act
            final String code = generate(meta);

            // Assert
            assertThat(code).contains("extends " + BASE_CLASS);
        }

        @Test
        void shouldStillIncludeCrudInterfacesWithBaseType() {

            // Arrange
            final EntityMetadata meta
                = GeneratorTestHelper.metadataWithBaseInterface(CrudOperationSet.all(), BASE_INTERFACE);

            // Act
            final String code = generate(meta);

            // Assert
            assertThat(code).contains(MVC_SAVE);
            assertThat(code).contains(MVC_FIND_BY_ID);
            assertThat(code).contains(REST_CONTROLLER_ANNOTATION);
        }
    }

    @Nested
    class CustomDependencyTests {

        /** Custom dependency type for a search service. */
        private static final CustomDependency SEARCH_DEP = new CustomDependency(
            ClassName.get(GeneratorTestHelper.PACKAGE_NAME, "SearchService"), "searchService", "getSearchService");

        @Test
        void shouldGenerateFieldForCustomDependency() {

            // Arrange
            final EntityMetadata meta = GeneratorTestHelper.metadataWithCustomDependencies(CrudOperationSet.all(),
                BASE_INTERFACE, List.of(SEARCH_DEP));

            // Act
            final String code = generate(meta);

            // Assert
            assertThat(code).contains("private final SearchService searchService");
        }

        @Test
        void shouldGenerateConstructorParamForCustomDependency() {

            // Arrange
            final EntityMetadata meta = GeneratorTestHelper.metadataWithCustomDependencies(CrudOperationSet.all(),
                BASE_INTERFACE, List.of(SEARCH_DEP));

            // Act
            final String code = generate(meta);

            // Assert
            assertThat(code).contains("final SearchService searchService");
            assertThat(code).contains("this.searchService = searchService");
        }

        @Test
        void shouldGenerateGetterOverrideForCustomDependency() {

            // Arrange
            final EntityMetadata meta = GeneratorTestHelper.metadataWithCustomDependencies(CrudOperationSet.all(),
                BASE_INTERFACE, List.of(SEARCH_DEP));

            // Act
            final String code = generate(meta);

            // Assert
            assertThat(code).contains("@Override");
            assertThat(code).contains("public SearchService getSearchService()");
            assertThat(code).contains("return searchService");
        }

        @Test
        void shouldEmitNoPreAuthorizeForBareSecuredBecauseUrlBasedHandlesIt() {

            // Arrange — bare-@Secured: the role-matrix decision flows through HTTP-layer URL authorisation
            // contributed by EntitySecurityContribution; the generated controller carries NO class-level
            // @PreAuthorize. (See application-contract-security#EntitySecurityContribution.)
            final DtoContext context = new DtoContext(DtoConfig.DEFAULT, DtoNamingConfig.DEFAULT, SecurityConfig.bare(),
                ObservedConfig.disabled(), LoggedConfig.disabled(), CachedConfig.disabled(), EventsConfig.disabled());
            final EntityMetadata meta
                = GeneratorTestHelper.metadataWithOpsAndDtoContext(CrudOperationSet.all(), context);

            // Act
            final String code = generate(meta);

            // Assert
            assertThat(code).doesNotContain(PRE_AUTHORIZE_SHORT);
        }

        @Test
        void shouldEmitNoPreAuthorizeWhenSecurityDisabled() {

            // Arrange — explicit disabled config (= no @Secured on source).
            final DtoContext context = new DtoContext(DtoConfig.DEFAULT, DtoNamingConfig.DEFAULT,
                SecurityConfig.disabled(), ObservedConfig.disabled(), LoggedConfig.disabled(), CachedConfig.disabled(),
                EventsConfig.disabled());
            final EntityMetadata meta
                = GeneratorTestHelper.metadataWithOpsAndDtoContext(CrudOperationSet.all(), context);

            // Act
            final String code = generate(meta);

            // Assert
            assertThat(code).doesNotContain(PRE_AUTHORIZE_SHORT);
        }

        @Test
        void shouldEmitNoPreAuthorizeForNonUniformRoleMatrixBecauseUrlBasedHandlesIt() {

            // Arrange — read=USER, write=ADMIN, delete inherits write. The role-matrix decision flows
            // through HTTP-layer URL authorisation contributed by EntitySecurityContribution; the
            // generated controller carries NO @PreAuthorize. The matrix surface is the SPI bean,
            // not the controller annotations.
            final SecurityConfig security
                = new SecurityConfig(true, new SecurityRoleMatrix(List.of("USER"), List.of(ADMIN_ROLE), List.of()),
                    SecurityPreAuthConfig.none(), false, CsrfMode.DISABLED, SecurityCorsConfig.inherit(), Map.of());
            final DtoContext context = new DtoContext(DtoConfig.DEFAULT, DtoNamingConfig.DEFAULT, security,
                ObservedConfig.disabled(), LoggedConfig.disabled(), CachedConfig.disabled(), EventsConfig.disabled());
            final EntityMetadata meta
                = GeneratorTestHelper.metadataWithOpsAndDtoContext(CrudOperationSet.all(), context);

            // Act
            final String code = generate(meta);

            // Assert
            assertThat(code).doesNotContain(PRE_AUTHORIZE_SHORT);
        }

        @Test
        void shouldEmitPerMethodPreAuthorizeWhenPreAuthSlotIsSet() {

            // Arrange — uniform role matrix with one per-operation @PreAuth SpEL override on save.
            // The presence of the override forces per-method emission even though the matrix would
            // otherwise collapse to a single class-level annotation.
            final SecurityConfig security = new SecurityConfig(true,
                new SecurityRoleMatrix(List.of(ADMIN_ROLE), List.of(ADMIN_ROLE), List.of(ADMIN_ROLE)),
                new SecurityPreAuthConfig("", "", "hasRole('ADMIN') and #body.amount > 0", "", "", ""), false,
                CsrfMode.DISABLED, SecurityCorsConfig.inherit(), Map.of());
            final DtoContext context = new DtoContext(DtoConfig.DEFAULT, DtoNamingConfig.DEFAULT, security,
                ObservedConfig.disabled(), LoggedConfig.disabled(), CachedConfig.disabled(), EventsConfig.disabled());
            final EntityMetadata meta
                = GeneratorTestHelper.metadataWithOpsAndDtoContext(CrudOperationSet.all(), context);

            // Act
            final String code = generate(meta);

            // Assert
            assertThat(code).contains("@PreAuthorize(\"hasRole('ADMIN') and #body.amount > 0\")")
                .contains(SAVE_OVERRIDE_SIGNATURE);
        }

        @Test
        void shouldEmitClassLevelValidatedWhenValidationGroupsConfigured() {

            // Arrange — exercise the full controller pipeline (not just the support helper) so the
            // class-level @Validated is asserted against the same emitted source the runtime sees.
            final EntityMetadata meta = GeneratorTestHelper.metadataWithOpsAndDtoContext(CrudOperationSet.all(),
                groupsContext(List.of(ON_CREATE_GROUP)));

            // Act
            final String code = generate(meta);

            // Assert
            assertThat(code).contains("import org.springframework.validation.annotation.Validated;")
                .contains("import com.example.groups.OnCreate;");
            assertThat(code.substring(0, code.indexOf(CLASS_DECL))).contains("@Validated(OnCreate.class)");
        }

        @Test
        void shouldBindGroupedValidatedBodyOnWriteHandlersWhenValidationGroupsConfigured() {

            // Arrange
            final EntityMetadata meta = GeneratorTestHelper.metadataWithOpsAndDtoContext(CrudOperationSet.all(),
                groupsContext(List.of(ON_CREATE_GROUP)));

            // Act
            final String code = collapseWhitespace(generate(meta));

            // Assert
            assertThat(code).contains(GROUPED_CREATE_BODY)
                .contains("updateById(@PathVariable(\"id\") final UUID id, " + GROUPED_BODY)
                .contains(SAVE_DELEGATION)
                .doesNotContain("@Valid @RequestBody");
        }

        @Test
        void shouldEmitGroupedWriteOverridesWhenBaseTypeSuppressesTheOpenApiOverrides() {

            // Arrange
            final EntityMetadata meta = GeneratorTestHelper.metadataWithBaseInterfaceAndDtoContext(
                CrudOperationSet.all(), BASE_INTERFACE, groupsContext(List.of(ON_CREATE_GROUP)));

            // Act
            final String code = collapseWhitespace(generate(meta));

            // Assert
            assertThat(code).contains(SAVE_OVERRIDE_SIGNATURE)
                .contains(GROUPED_CREATE_BODY)
                .contains(SAVE_DELEGATION)
                .contains("public ResponseEntity<?> updateById(@PathVariable(\"id\") final UUID id, " + GROUPED_BODY)
                .contains("return MvcControllerUpdateById.super.updateById(id, body, ifMatch, ifUnmodifiedSince);");
        }

        @Test
        void shouldBindCreateGroupOnSaveAndJakartaValidOnUpdateWhenNoValidationGroupsConfigured() {

            // Arrange
            final EntityMetadata meta
                = GeneratorTestHelper.metadataWithOpsAndDtoContext(CrudOperationSet.all(), DtoContext.DEFAULT);

            // Act
            final String code = collapseWhitespace(generate(meta));

            // Assert
            assertThat(code).contains("@Validated({Default.class, RequiredOnCreate.class}) @RequestBody final ")
                .contains("final UUID id, @Valid @RequestBody final ");
        }

        @Test
        void shouldNotEmitWriteOverridesWhenNoValidationGroupsAndBaseTypeConfigured() {

            // Arrange
            final EntityMetadata meta = GeneratorTestHelper
                .metadataWithBaseInterfaceAndDtoContext(CrudOperationSet.all(), BASE_INTERFACE, DtoContext.DEFAULT);

            // Act
            final String code = generate(meta);

            // Assert
            assertThat(code).doesNotContain(SAVE_OVERRIDE_SIGNATURE).doesNotContain(VALIDATED);
        }

        @Test
        void shouldReuseExistingFieldWhenNameMatches() {

            // Arrange — "companyInputAdapter" matches the controller's existing field. PATCH_BY_ID also
            // brings the controller PatchPayloadParser façade and per-entity MergeDtoPatchParser fields,
            // so the generated controller has multiple `private final` slots — the custom-dependency
            // wiring must not introduce a duplicate companyInputAdapter field.
            final CustomDependency dep
                = new CustomDependency(ClassName.get(GeneratorTestHelper.PACKAGE_NAME, "CompanyInputAdapter"),
                    "companyInputAdapter", "getCompanyInputAdapter");
            final EntityMetadata meta = GeneratorTestHelper.metadataWithCustomDependencies(CrudOperationSet.all(),
                BASE_INTERFACE, List.of(dep));

            // Act
            final String code = generate(meta);

            // Assert
            assertThat(code).contains("public CompanyInputAdapter getCompanyInputAdapter()");
            final long inputAdapterFieldCount
                = code.lines().filter(l -> l.contains("private final CompanyInputAdapter companyInputAdapter")).count();
            assertThat(inputAdapterFieldCount).isEqualTo(1);
        }
    }

    // RFC 9110 sections 13.1.4 and 13.2.2: one evaluation order for every write, If-Match first and
    // If-Unmodified-Since only when it is absent.
    @Nested
    class ConditionalWritePreconditionTests {

        @Test
        void shouldEvaluateWritePreconditionInRfcOrderWhenEntityIsVersionedAndAuditable() {

            // Arrange
            final EntityMetadata meta
                = GeneratorTestHelper.versionedSplitMetadata(CrudOperationSet.all(), List.of(), SourceKind.RECORD);

            // Act
            final String code = collapseWhitespace(generate(meta));

            // Assert
            assertThat(code)
                .contains("WritePreconditions.passes(ifMatch, loaded.version(),"
                    + " ifUnmodifiedSince, loaded.lastModifiedAt())")
                .doesNotContain("ifUnmodifiedSincePasses");
        }

        @Test
        void shouldEvaluateRestorePreconditionInTheSameOrderWhenEntityIsRestorable() {

            // Arrange
            final EntityMetadata restorable = GeneratorTestHelper.restorableVersionedMetadata(CrudOperationSet.all());

            // Act
            final String code = collapseWhitespace(generate(restorable));

            // Assert
            assertThat(code).contains("buildRestorePrecondition(")
                .contains("WritePreconditions.passes(ifMatch, loaded.version(), ifUnmodifiedSince,"
                    + " loaded.lastModifiedAt())");
        }
    }
}

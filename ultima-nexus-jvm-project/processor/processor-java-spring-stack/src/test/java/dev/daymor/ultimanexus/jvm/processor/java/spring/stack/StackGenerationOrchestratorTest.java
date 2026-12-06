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
import java.util.Set;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EmbeddableTypeInfo;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipCodegen;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipKind;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipMapping;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipPersistence;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.element.GetterNames;
import dev.daymor.ultimanexus.jvm.processor.common.identity.DefaultIdentityMethodBuilder;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.java.jpa.EntityJpaDetections;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link StackGenerationOrchestrator} verifying
 * that the orchestrator produces the correct set of files.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class StackGenerationOrchestratorTest {

    /** Test package name. */
    private static final String PACKAGE_NAME = "com.example";

    /** Test entity name. */
    private static final String ENTITY_NAME = "Company";

    /** The processor name used in @Generated. */
    private static final String PROCESSOR_NAME = "test.Processor";

    /** UUID class name for ID type. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The no-inheritance strategy constant. */
    private static final String INHERITANCE_NONE = "NONE";

    /**
     * Total number of generated CRUD files (without embeddables). When the operation set carries
     * {@code COUNT}, the auxiliary filter-chain files are also emitted: typed filter-request
     * companions ({@code Specifications}, {@code CustomSpecResolver}, {@code Paths},
     * {@code FetchPaths}, {@code InverseRegistry}, {@code ProjectionLeafRegistry},
     * {@code ProjectionLeafRegistryConfig}). The base CRUD stack is 7 files (entity, repository,
     * the composed {@code OutputPort} interface, its {@code PersistenceAdapter} impl, service,
     * input adapter, controller); when {@code PATCH_BY_ID} is enabled the per-entity
     * {@code PatchApplier} is added (1) plus — since {@code MERGE_DTO} is always in the default
     * {@code @Patch.allowed} set — the per-entity {@code MergeDtoPatchParserConfig} bean (1); the
     * count-only auxiliary set adds 7 — total 16 when {@code @GenerateApplication} (or any
     * {@code CrudOperationSet.all()} variant) is in play.
     */
    private static final int TOTAL_FILES = 16;

    /** Address source type. */
    private static final ClassName ADDRESS_TYPE = ClassName.get(PACKAGE_NAME, "Address");

    /** Generated embeddable class name. */
    private static final ClassName ADDRESS_EMBEDDABLE = ClassName.get(PACKAGE_NAME, "AddressEmbeddable");

    /** Index of the composed port-interface file in the generated list. */
    private static final int OUTPUT_PORT_INDEX = 2;

    /** Index of the persistence-adapter (impl) file in the generated list. */
    private static final int PERSISTENCE_ADAPTER_INDEX = 3;

    /** Index of the service file in the generated list. */
    private static final int SERVICE_INDEX = 4;

    /** Index of the input adapter file in the generated list. */
    private static final int INPUT_ADAPTER_INDEX = 5;

    /** Index of the controller file in the generated list. */
    private static final int CONTROLLER_INDEX = 6;

    /** Property field name used in tests. */
    private static final String NAME_FIELD = "name";

    /** Street field name. */
    private static final String STREET_FIELD = "street";

    /** Address field name. */
    private static final String ADDRESS_FIELD = "address";

    /** Expected getter name in generated entity. */
    private static final String GET_NAME = "getName()";

    /** Marker substring identifying the generated controller file across test cases. */
    private static final String CONTROLLER_CLASS_MARKER = "class CompanyController";

    /** {@code FIND_ALL} operation literal — used by tests scoping to the unfiltered find-all surface. */
    private static final String FIND_ALL_OP = "FIND_ALL";

    /** Cursor-branch instanceof guard the HATEOAS find-all override emits. */
    private static final String CURSOR_BRANCH_GUARD = "if (raw.getBody() instanceof CursoredPage<?> cursored)";

    /** Cursor-branch assembler call prefix the HATEOAS find-all override emits. */
    private static final String CURSOR_ASSEMBLE_PREFIX
        = "CursorPagedModelAssembler.assemble(cursored, cursorEncoder, urlPrefix,";

    /** Find-all-filtered super-delegation literal asserted by HATEOAS tests. */
    private static final String FIND_ALL_FILTERED_SUPER
        = "MvcControllerFindAllFiltered.super.findAllFiltered(filter, query)";

    private static
        EntityMetadata createMetadata(final CrudOperationSet ops, final List<PropertyDescriptor> properties) {

        return createMetadata(ops, properties, List.of());
    }

    private static EntityMetadata createMetadata(
        final CrudOperationSet ops, final List<PropertyDescriptor> properties,
        final List<EmbeddableTypeInfo> embeddableTypes) {

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, "CompanyEntity"))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(properties, embeddableTypes)
            .api(ops, "/companies")
            .persistence("company", SourceKind.RECORD, PersistenceFlags.NONE,
                new InheritanceInfo(INHERITANCE_NONE, "dtype", ""), PersistenceConfig.EMPTY)
            .build();
    }

    private static StackGenerationOrchestrator createOrchestrator() {

        return new StackGenerationOrchestrator(new DefaultIdentityMethodBuilder(), PROCESSOR_NAME);
    }

    @Nested
    class AllOperationsTests {

        @Test
        void shouldGenerateSevenFiles() {

            // Arrange
            final EntityMetadata metadata = createMetadata(CrudOperationSet.all(), List.of());

            // Act
            final List<JavaFile> files = createOrchestrator().generateAll(metadata);

            // Assert
            assertThat(files).hasSize(TOTAL_FILES);
        }

        @Test
        void shouldGenerateEntityAsFirstFile() {

            // Arrange
            final EntityMetadata metadata = createMetadata(CrudOperationSet.all(), List.of());

            // Act
            final List<JavaFile> files = createOrchestrator().generateAll(metadata);

            // Assert
            assertThat(files.getFirst().toString()).contains("class CompanyEntity");
        }

        @Test
        void shouldGenerateRepositoryAsSecondFile() {

            // Arrange
            final EntityMetadata metadata = createMetadata(CrudOperationSet.all(), List.of());

            // Act
            final List<JavaFile> files = createOrchestrator().generateAll(metadata);

            // Assert
            assertThat(files.get(1).toString()).contains("interface CompanyRepository");
        }

        @Test
        void shouldGenerateOutputPortInterfaceAsThirdFile() {

            // Arrange
            final EntityMetadata metadata = createMetadata(CrudOperationSet.all(), List.of());

            // Act
            final List<JavaFile> files = createOrchestrator().generateAll(metadata);

            // Assert
            assertThat(files.get(OUTPUT_PORT_INDEX).toString()).contains("interface CompanyOutputPort");
        }

        @Test
        void shouldGeneratePersistenceAdapterAsFourthFile() {

            // Arrange
            final EntityMetadata metadata = createMetadata(CrudOperationSet.all(), List.of());

            // Act
            final List<JavaFile> files = createOrchestrator().generateAll(metadata);

            // Assert
            assertThat(files.get(PERSISTENCE_ADAPTER_INDEX).toString()).contains("class CompanyPersistenceAdapter");
        }

        @Test
        void shouldGenerateServiceAsFifthFile() {

            // Arrange
            final EntityMetadata metadata = createMetadata(CrudOperationSet.all(), List.of());

            // Act
            final List<JavaFile> files = createOrchestrator().generateAll(metadata);

            // Assert
            assertThat(files.get(SERVICE_INDEX).toString()).contains("class CompanyService");
        }

        @Test
        void shouldGenerateInputAdapterAsSixthFile() {

            // Arrange
            final EntityMetadata metadata = createMetadata(CrudOperationSet.all(), List.of());

            // Act
            final List<JavaFile> files = createOrchestrator().generateAll(metadata);

            // Assert
            assertThat(files.get(INPUT_ADAPTER_INDEX).toString()).contains("class CompanyInputAdapter");
        }

        @Test
        void shouldGenerateControllerAsSixthFile() {

            // Arrange
            final EntityMetadata metadata = createMetadata(CrudOperationSet.all(), List.of());

            // Act
            final List<JavaFile> files = createOrchestrator().generateAll(metadata);

            // Assert
            assertThat(files.get(CONTROLLER_INDEX).toString()).contains(CONTROLLER_CLASS_MARKER);
        }
    }

    @Nested
    class EntityGenerationTests {

        @Test
        void shouldGenerateEntityWithProperties() {

            // Arrange
            final PropertyDescriptor nameProperty
                = new PropertyDescriptor(NAME_FIELD, TypeName.get(String.class), List.of(), false, false, false, null);
            final EntityMetadata metadata = createMetadata(CrudOperationSet.all(), List.of(nameProperty));

            // Act
            final List<JavaFile> files = createOrchestrator().generateAll(metadata);

            // Assert
            final String entityCode = files.getFirst().toString();
            assertThat(entityCode).contains("@Entity");
            assertThat(entityCode).contains("@Table");
            assertThat(entityCode).contains(GET_NAME);
        }

        @Test
        void shouldGenerateEntityWithGeneratedAnnotation() {

            // Arrange
            final EntityMetadata metadata = createMetadata(CrudOperationSet.all(), List.of());

            // Act
            final List<JavaFile> files = createOrchestrator().generateAll(metadata);

            // Assert
            assertThat(files.getFirst().toString()).contains("@Generated");
        }

        @Test
        void shouldPreserveNullableAnnotationOnProperties() {

            // Arrange
            final List<com.squareup.javapoet.AnnotationSpec> nullable = List.of(com.squareup.javapoet.AnnotationSpec
                .builder(dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames.NULLABLE)
                .build());
            final PropertyDescriptor nullableProp
                = new PropertyDescriptor(NAME_FIELD, TypeName.get(String.class), nullable, false, false, false, null);
            final EntityMetadata metadata = createMetadata(CrudOperationSet.all(), List.of(nullableProp));

            // Act
            final List<JavaFile> files = createOrchestrator().generateAll(metadata);

            // Assert
            final String entityCode = files.getFirst().toString();
            assertThat(entityCode).contains("@Nullable");
            assertThat(entityCode).contains(GET_NAME);
        }
    }

    @Nested
    class ControllerPathTests {

        @Test
        void shouldUseRestPathFromMetadata() {

            // Arrange
            final EntityMetadata metadata = createMetadata(CrudOperationSet.all(), List.of());

            // Act
            final List<JavaFile> files = createOrchestrator().generateAll(metadata);

            // Assert
            final String controllerCode = files.get(CONTROLLER_INDEX).toString();
            assertThat(controllerCode).contains("@RequestMapping(\"/companies\")");
        }
    }

    @Nested
    class EmbeddableGenerationTests {

        @Test
        void shouldGenerateEmbeddableFilesForAutoDetectedTypes() {

            // Arrange
            final PropertyDescriptor streetProp = new PropertyDescriptor(STREET_FIELD, TypeName.get(String.class),
                List.of(), false, false, false, null);
            final EmbeddableTypeInfo addressInfo = new EmbeddableTypeInfo(ADDRESS_EMBEDDABLE, ADDRESS_TYPE,
                List.of(streetProp), List.of(), false, List.of(), ADDRESS_FIELD, GetterNames.OwnerShape.BEAN);
            final PropertyDescriptor addressProp
                = new PropertyDescriptor(ADDRESS_FIELD, ADDRESS_TYPE, List.of(), false, false, true, null);
            final EntityMetadata metadata
                = createMetadata(CrudOperationSet.all(), List.of(addressProp), List.of(addressInfo));

            // Act
            final List<JavaFile> files = createOrchestrator().generateAll(metadata);

            // Assert — base CRUD stack + count auxiliary set + 1 embeddable
            assertThat(files).hasSize(TOTAL_FILES + 1);
            final String embeddableCode = files.get(TOTAL_FILES).toString();
            assertThat(embeddableCode).contains("@Embeddable");
            assertThat(embeddableCode).contains("class AddressEmbeddable");
        }

        @Test
        void shouldReplaceAutoEmbeddableTypeInEntity() {

            // Arrange
            final PropertyDescriptor streetProp = new PropertyDescriptor(STREET_FIELD, TypeName.get(String.class),
                List.of(), false, false, false, null);
            final EmbeddableTypeInfo addressInfo = new EmbeddableTypeInfo(ADDRESS_EMBEDDABLE, ADDRESS_TYPE,
                List.of(streetProp), List.of(), false, List.of(), ADDRESS_FIELD, GetterNames.OwnerShape.BEAN);
            final PropertyDescriptor addressProp
                = new PropertyDescriptor(ADDRESS_FIELD, ADDRESS_TYPE, List.of(), false, false, true, null);
            final EntityMetadata metadata
                = createMetadata(CrudOperationSet.all(), List.of(addressProp), List.of(addressInfo));

            // Act
            final List<JavaFile> files = createOrchestrator().generateAll(metadata);

            // Assert — entity uses AddressEmbeddable, not Address
            final String entityCode = files.getFirst().toString();
            assertThat(entityCode).contains("@Embedded");
            assertThat(entityCode).contains("AddressEmbeddable address");
        }

        @Test
        void shouldNotGenerateEmbeddableFilesWhenNone() {

            // Arrange
            final EntityMetadata metadata = createMetadata(CrudOperationSet.all(), List.of());

            // Act
            final List<JavaFile> files = createOrchestrator().generateAll(metadata);

            // Assert — only the unified CRUD + count auxiliary stack
            assertThat(files).hasSize(TOTAL_FILES);
        }
    }

    @Nested
    @SuppressWarnings("PMD.TooManyMethods")
    class HateoasTests {

        /** Snippet emitted by every entity-shaping HATEOAS override — the self-link wrap. */
        private static final String EXPECTED_ENTITY_MODEL_WRAP = "EntityModel.of(entity).add(selfLink)";

        /** Field name for the singular {@code Department} relationship used across the tests. */
        private static final String DEPT_FIELD = "department";

        /** Source-class simple name for the singular {@code Department} relationship target. */
        private static final String DEPT_TARGET = "Department";

        /** Snippet emitted by the link builder for every relationship-link method declaration. */
        private static final String LINK_BUILDER_REL_METHOD = "public LinkBag relationshipLinks(";

        /** Snippet emitted by the link builder for the singular {@code department} link bag entry. */
        private static final String DEPT_BAG_ADD = "bagBuilder.add(\"department\"";

        /** Snippet emitted by the link builder for the plural {@code tags} link bag entry. */
        private static final String TAGS_BAG_ADD = "bagBuilder.add(\"tags\"";

        /** Field name for the plural {@code tags} relationship used in the many-to-many test. */
        private static final String TAGS_FIELD = "tags";

        /** Marker substring identifying the generated link-builder file across the relationship tests. */
        private static final String LINK_BUILDER_CLASS_MARKER = "public final class CompanyLinkBuilder";

        /** Snippet emitted by every write-affordance-bearing HATEOAS override — the affordances wrap. */
        private static final String EXPECTED_AFFORDANCES_WRAP
            = "Affordances.of(linkBuilder.selfFor(urlPrefix, entity.getId()))";

        /**
         * Minimum count of distinct {@code Affordances.of(linkBuilder.selfFor(...))} chains the controller emits when
         * the operation set is "all" — one per entity-shaping surface (findById + save + updateById + patchById).
         */
        private static final long MIN_AFFORDANCES = 4L;

        @Test
        void shouldNotGenerateLinkBuilderWhenHateoasDisabled() {

            // Arrange
            final EntityMetadata metadata = createMetadata(CrudOperationSet.all(), List.of());

            // Act
            final List<JavaFile> files = createOrchestrator().generateAll(metadata);

            // Assert — TOTAL_FILES already excludes the link builder; presence assertion confirms.
            assertThat(files).hasSize(TOTAL_FILES);
            assertThat(files).noneMatch(file -> file.toString().contains("class CompanyLinkBuilder"));
        }

        @Test
        void shouldGenerateLinkBuilderWhenHateoasEnabled() {

            // Arrange
            final EntityMetadata metadata = createMetadata(CrudOperationSet.all(), List.of());
            final QueryConfig hateoasOnly = hateoasEnabledConfig();

            // Act
            final List<JavaFile> files
                = createOrchestrator().generateAll(metadata, EntityJpaDetections.empty(), hateoasOnly);

            // Assert — extra link-builder file appears alongside the regular stack.
            assertThat(files).hasSize(TOTAL_FILES + 1);
            assertThat(files).anyMatch(file -> file.toString().contains(LINK_BUILDER_CLASS_MARKER));
            assertThat(files).anyMatch(
                file -> file.toString().contains("@Component") && file.toString().contains("LinkContributionRegistry"));
        }

        @Test
        void shouldInjectLinkBuilderAndResolverIntoControllerWhenHateoasEnabled() {

            // Arrange
            final EntityMetadata metadata = createMetadata(CrudOperationSet.all(), List.of());

            // Act
            final String controller = generateController(metadata, hateoasEnabledConfig());

            // Assert
            assertThat(controller).contains("private final CompanyLinkBuilder linkBuilder;");
            assertThat(controller).contains("private final HateoasLinkContextResolver hateoasLinkContextResolver;");
            assertThat(controller).contains("final CompanyLinkBuilder linkBuilder");
            assertThat(controller).contains("final HateoasLinkContextResolver hateoasLinkContextResolver");
        }

        @Test
        void shouldEmitFindByIdOverrideWrappingResponseInEntityModel() {

            // Arrange
            final EntityMetadata metadata = createMetadata(CrudOperationSet.all(), List.of());

            // Act
            final String controller = generateController(metadata, hateoasEnabledConfig());

            // Assert
            assertThat(controller).contains("public ResponseEntity<?> findById(@PathVariable(\"id\") final UUID id");
            assertThat(controller).contains("MvcControllerFindById.super.findById(id, ifNoneMatch, ifModifiedSince)");
            assertThat(controller).contains(EXPECTED_ENTITY_MODEL_WRAP);
            assertThat(controller).contains("linkBuilder.selfFor(urlPrefix, entity.getId())");
            assertThat(controller).contains("linkBuilder.contributedLinks(entity, urlPrefix)");
        }

        @Test
        void shouldEmitWriteAffordancesOnFindByIdSelfLinkWhenWriteOpsEnabled() {

            // Arrange
            final EntityMetadata metadata = createMetadata(CrudOperationSet.all(), List.of());

            // Act
            final String controller = generateController(metadata, hateoasEnabledConfig());

            // Assert
            assertThat(controller).contains(EXPECTED_AFFORDANCES_WRAP);
            assertThat(controller).contains("HttpMethod.PUT");
            assertThat(controller).contains("HttpMethod.PATCH");
            assertThat(controller).contains("HttpMethod.DELETE");
            assertThat(controller).contains(".withInput(CompanyEntity.class)");
            assertThat(controller).contains(".withName(\"updateCompanyEntity\")");
            assertThat(controller).contains(".build().toLink()");
        }

        @Test
        void shouldEmitSaveOverrideWrappingResponseInEntityModel() {

            // Arrange
            final EntityMetadata metadata = createMetadata(CrudOperationSet.all(), List.of());

            // Act
            final String controller = generateController(metadata, hateoasEnabledConfig());

            // Assert
            assertThat(controller).contains("public ResponseEntity<?> save(")
                .contains("@Validated({Default.class, RequiredOnCreate.class}) @RequestBody final CompanyEntity body)");
            assertThat(controller).contains("MvcControllerSave.super.save(body)");
            assertThat(controller).contains(EXPECTED_ENTITY_MODEL_WRAP);
            assertThat(controller).contains(EXPECTED_AFFORDANCES_WRAP);
        }

        @Test
        void shouldEmitUpdateByIdOverrideWithValidOnRequestBody() {

            // Arrange
            final EntityMetadata metadata = createMetadata(CrudOperationSet.all(), List.of());

            // Act
            final String controller = generateController(metadata, hateoasEnabledConfig());

            // Assert — HATEOAS-wrap override of updateById must propagate @Valid on the request body so
            // bean-validation constraints fire on PUT just as they do on POST.
            assertThat(controller).contains("@Valid @RequestBody final CompanyEntity body");
        }

        @Test
        void shouldEmitWriteAffordancesOnUpdateByIdAndPatchByIdSelfLinksWhenWriteOpsEnabled() {

            // Arrange
            final EntityMetadata metadata = createMetadata(CrudOperationSet.all(), List.of());

            // Act — Affordances must appear on every write-surface response (save, update, patch),
            // not just findById, so HAL-FORMS clients see _templates on every persistence interaction.
            final String controller = generateController(metadata, hateoasEnabledConfig());
            final long affordanceWraps
                = controller.lines().filter(line -> line.contains("Affordances.of(linkBuilder.selfFor(")).count();

            // Assert — one per surface (findById + save + updateById + patchById = 4 by default).
            assertThat(affordanceWraps).isGreaterThanOrEqualTo(MIN_AFFORDANCES);
        }

        @Test
        void shouldEmitWriteAffordancesOnFindAllRowSelfLinksWhenWriteOpsEnabled() {

            // Arrange
            final EntityMetadata metadata = createMetadata(CrudOperationSet.all(), List.of());

            // Act — affordances must also appear on EACH ROW of paged responses so collection clients see
            // _templates per item.
            final String controller = generateController(metadata, hateoasEnabledConfig());

            // Assert — both the cursor-branch row (typedRow) and offset-branch row (row) carry the affordance chain.
            assertThat(controller).contains("Affordances.of(linkBuilder.selfFor(urlPrefix, row.getId()))");
            assertThat(controller).contains("Affordances.of(linkBuilder.selfFor(urlPrefix, typedRow.getId()))");
        }

        @Test
        void shouldEmitFindAllPagedModelOverrideWhenFilteringDisabled() {

            // Arrange — operations.all() flips on count → filterChainEnabled, so the controller wires
            // findAllFiltered. Use a minimal op set to exercise the unfiltered findAll override path.
            final EntityMetadata metadata = createMetadata(CrudOperationSet.of(FIND_ALL_OP), List.of());

            // Act
            final String controller = generateController(metadata, hateoasEnabledConfig());

            // Assert
            assertThat(controller)
                .contains("public ResponseEntity<?> findAll(final FindAllQuery<CompanyEntity> query)");
            assertThat(controller).contains("MvcControllerFindAll.super.findAll(query)");
            assertThat(controller).contains("PagedModel.of(content, metadata)");
            assertThat(controller)
                .contains("linkBuilder.pageLinks(urlPrefix, (int) pageNumber, (int) pageSize, (int) totalPages)");
        }

        @Test
        void shouldEmitFindAllFilteredPagedModelOverrideWhenFilteringEnabled() {

            // Arrange
            final EntityMetadata metadata = createMetadata(CrudOperationSet.all(), List.of());
            final QueryConfig filterableAndHateoas = new QueryConfig(PACKAGE_NAME, ENTITY_NAME, List.of(), List.of(),
                List.of(), true, false, false, Set.of(), Set.of(), true, false, false);

            // Act
            final String controller = generateController(metadata, filterableAndHateoas);

            // Assert
            assertThat(controller).contains(
                "public ResponseEntity<?> findAllFiltered(@ModelAttribute final CompanyFilterRequest filter,");
            assertThat(controller).contains(FIND_ALL_FILTERED_SUPER);
        }

        @Test
        void shouldEmitCursorBranchInFindAllOverrideWhenHateoasEnabled() {

            // Arrange
            final EntityMetadata metadata = createMetadata(CrudOperationSet.of(FIND_ALL_OP), List.of());

            // Act
            final String controller = generateController(metadata, hateoasEnabledConfig());

            // Assert — cursor branch precedes Page<?> branch + delegates to assembler with literal rest path.
            assertThat(controller).contains(CURSOR_BRANCH_GUARD);
            assertThat(controller).contains(CURSOR_ASSEMBLE_PREFIX);
            assertThat(controller).contains("\"/companies\"");
            assertThat(controller).contains("private final CursorEncoder cursorEncoder;");
        }

        @Test
        void shouldEmitCursorBranchInFindAllFilteredOverrideWhenHateoasAndFilterEnabled() {

            // Arrange
            final EntityMetadata metadata = createMetadata(CrudOperationSet.all(), List.of());
            final QueryConfig filterableAndHateoas = new QueryConfig(PACKAGE_NAME, ENTITY_NAME, List.of(), List.of(),
                List.of(), true, false, false, Set.of(), Set.of(), true, false, false);

            // Act
            final String controller = generateController(metadata, filterableAndHateoas);

            // Assert — cursor branch lives inside findAllFiltered too, with both branches present.
            assertThat(controller).contains(FIND_ALL_FILTERED_SUPER);
            assertThat(controller).contains(CURSOR_BRANCH_GUARD);
            assertThat(controller).contains("if (raw.getBody() instanceof Page<?> page)");
            assertThat(controller).contains(CURSOR_ASSEMBLE_PREFIX);
        }

        @Test
        void shouldEmitEditAndCollectionRelsOnEntityWrapsWhenWriteOpsEnabled() {

            // Arrange
            final EntityMetadata metadata = createMetadata(CrudOperationSet.all(), List.of());

            // Act — IANA edit + collection rels must accompany every single-entity wrap (findById/save/update/patch),
            // matching the 2026 HAL baseline (RFC 8288 + adidas / Spring HATEOAS guidance).
            final String controller = generateController(metadata, hateoasEnabledConfig());
            final long editLinks
                = controller.lines().filter(line -> line.contains("entityModel.add(linkBuilder.editFor(")).count();
            final long collectionLinks = controller.lines()
                .filter(line -> line.contains("entityModel.add(linkBuilder.collectionTemplate("))
                .count();

            // Assert — one per entity-shaping surface (findById + save + updateById + patchById = 4 each).
            assertThat(editLinks).isGreaterThanOrEqualTo(MIN_AFFORDANCES);
            assertThat(collectionLinks).isGreaterThanOrEqualTo(MIN_AFFORDANCES);
        }

        @Test
        void shouldNotEmitEditRelOnEntityWrapsWhenOnlyReadOpsEnabled() {

            // Arrange — read-only entity (findById + findAll, no write surface).
            final EntityMetadata metadata = createMetadata(CrudOperationSet.of("FIND_BY_ID", FIND_ALL_OP), List.of());

            // Act
            final String controller = generateController(metadata, hateoasEnabledConfig());

            // Assert — collection rel still emitted (always-on for single-entity wraps), edit rel suppressed.
            assertThat(controller).contains("entityModel.add(linkBuilder.collectionTemplate(urlPrefix))");
            assertThat(controller).doesNotContain("linkBuilder.editFor(");
        }

        @Test
        void shouldEmitSearchRelOnPagedAndCursorModelsWhenFilteringEnabled() {

            // Arrange
            final EntityMetadata metadata = createMetadata(CrudOperationSet.all(), List.of());
            final QueryConfig filterableAndHateoas = new QueryConfig(PACKAGE_NAME, ENTITY_NAME, List.of(), List.of(),
                List.of(), true, false, false, Set.of(), Set.of(), true, false, false);

            // Act
            final String controller = generateController(metadata, filterableAndHateoas);

            // Assert — IANA search rel emitted on both the offset (paged) and cursor branches.
            assertThat(controller).contains("paged.add(linkBuilder.searchTemplate(urlPrefix))");
            assertThat(controller).contains("cursorModel.add(linkBuilder.searchTemplate(urlPrefix))");
        }

        @Test
        void shouldNotEmitSearchRelWhenFilteringDisabled() {

            // Arrange — filterable=false; search-rel emission must be gated on filterEnabled.
            final EntityMetadata metadata = createMetadata(CrudOperationSet.of(FIND_ALL_OP), List.of());

            // Act
            final String controller = generateController(metadata, hateoasEnabledConfig());

            // Assert
            assertThat(controller).doesNotContain("linkBuilder.searchTemplate(");
            assertThat(controller).doesNotContain("SEARCH_TEMPLATE");
        }

        @Test
        void shouldNotEmitOverridesWhenHateoasDisabled() {

            // Arrange
            final EntityMetadata metadata = createMetadata(CrudOperationSet.all(), List.of());

            // Act
            final String controller = generateController(metadata, QueryConfig.disabled());

            // Assert — no HATEOAS wiring leaks into the regular controller.
            assertThat(controller).doesNotContain("EntityModel");
            assertThat(controller).doesNotContain("Affordances");
            assertThat(controller).doesNotContain("LinkBuilder linkBuilder");
            assertThat(controller).doesNotContain("CursorEncoder");
            assertThat(controller).doesNotContain("CursorPagedModelAssembler");
            assertThat(controller).doesNotContain("editFor(");
            assertThat(controller).doesNotContain("collectionTemplate(");
            assertThat(controller).doesNotContain("searchTemplate(");
        }

        @Test
        void shouldEmitSingularRelationshipLinkOnEntityWrapsWhenFindFlagSet() {

            // Arrange — Company has a Department relationship with FIND
            final PropertyDescriptor departmentRel
                = relationshipProperty(DEPT_FIELD, RelationshipDescriptor.Type.MANY_TO_ONE, DEPT_TARGET,
                    new RelationshipCodegen(true, false, false, false, false, false, true));
            final EntityMetadata metadata = createMetadata(CrudOperationSet.all(), List.of(departmentRel));

            // Act
            final String controller = generateController(metadata, hateoasEnabledConfig());

            // Assert — relationshipLinks() called per single-entity wrap (4×) and per row (offset + cursor).
            assertThat(controller).contains("linkBuilder.relationshipLinks(entity, urlPrefix)");
            assertThat(controller).contains("linkBuilder.relationshipLinks(row, urlPrefix)");
            assertThat(controller).contains("linkBuilder.relationshipLinks(typedRow, urlPrefix)");
        }

        @Test
        void shouldEmitSingularRelationshipFindOnLinkBuilder() {

            // Arrange
            final PropertyDescriptor departmentRel
                = relationshipProperty(DEPT_FIELD, RelationshipDescriptor.Type.MANY_TO_ONE, DEPT_TARGET,
                    new RelationshipCodegen(true, false, false, false, false, false, true));
            final EntityMetadata metadata = createMetadata(CrudOperationSet.all(), List.of(departmentRel));

            // Act
            final String linkBuilder = generateLinkBuilder(metadata, hateoasEnabledConfig());

            // Assert — link builder emits a "department" rel pointing at /departments/{targetId}
            assertThat(linkBuilder).contains(LINK_BUILDER_REL_METHOD);
            assertThat(linkBuilder).contains("entity.getDepartment() != null");
            assertThat(linkBuilder).contains(DEPT_BAG_ADD);
            assertThat(linkBuilder).contains("\"/departments/\"");
        }

        @Test
        void shouldEmitCollectionRelationshipLinkAndCountOnLinkBuilder() {

            // Arrange — Company has a Tag many-to-many with LINK + COUNT
            final PropertyDescriptor tagsRel
                = relationshipProperty(TAGS_FIELD, RelationshipDescriptor.Type.MANY_TO_MANY, "Tag",
                    new RelationshipCodegen(true, true, false, true, false, false, true));
            final EntityMetadata metadata = createMetadata(CrudOperationSet.all(), List.of(tagsRel));

            // Act
            final String linkBuilder = generateLinkBuilder(metadata, hateoasEnabledConfig());

            // Assert — both a "tags" rel and a "tagsCount" rel emitted at /companies/{id}/tags{,/count}
            assertThat(linkBuilder).contains(TAGS_BAG_ADD);
            assertThat(linkBuilder).contains("bagBuilder.add(\"tagsCount\"");
            assertThat(linkBuilder).contains("\"/companies/\"");
            assertThat(linkBuilder).contains("\"/tags\"");
            assertThat(linkBuilder).contains("\"/tags/count\"");
        }

        @Test
        void shouldNotEmitRelationshipLinkWhenHateoasLinkOptOut() {

            // Arrange — opt-out via @Relationship(hateoasLink = false)
            final PropertyDescriptor optedOutRel
                = relationshipProperty(DEPT_FIELD, RelationshipDescriptor.Type.MANY_TO_ONE, DEPT_TARGET,
                    new RelationshipCodegen(true, false, false, false, false, false, false));
            final EntityMetadata metadata = createMetadata(CrudOperationSet.all(), List.of(optedOutRel));

            // Act
            final String linkBuilder = generateLinkBuilder(metadata, hateoasEnabledConfig());

            // Assert — relationshipLinks() method exists (always-on for caller convenience) but adds nothing
            assertThat(linkBuilder).contains(LINK_BUILDER_REL_METHOD);
            assertThat(linkBuilder).doesNotContain(DEPT_BAG_ADD);
            assertThat(linkBuilder).doesNotContain("entity.getDepartment()");
        }

        @Test
        void shouldNotEmitSingularRelationshipLinkWhenFindFlagAbsent() {

            // Arrange — relationship with no FIND/SUB_RESOURCE/LINK feature → no reachable endpoint
            final PropertyDescriptor noEndpointRel
                = relationshipProperty(DEPT_FIELD, RelationshipDescriptor.Type.MANY_TO_ONE, DEPT_TARGET,
                    new RelationshipCodegen(false, false, false, false, false, false, true));
            final EntityMetadata metadata = createMetadata(CrudOperationSet.all(), List.of(noEndpointRel));

            // Act
            final String linkBuilder = generateLinkBuilder(metadata, hateoasEnabledConfig());

            // Assert — relationshipLinks() exists but emits no entry for the unreachable relationship
            assertThat(linkBuilder).doesNotContain(DEPT_BAG_ADD);
        }

        @Test
        void shouldNotEmitCollectionRelationshipLinkWhenLinkFlagAbsent() {

            // Arrange — many-to-many without LINK → no reachable endpoint
            final PropertyDescriptor noLinkRel
                = relationshipProperty(TAGS_FIELD, RelationshipDescriptor.Type.MANY_TO_MANY, "Tag",
                    new RelationshipCodegen(true, false, false, false, false, false, true));
            final EntityMetadata metadata = createMetadata(CrudOperationSet.all(), List.of(noLinkRel));

            // Act
            final String linkBuilder = generateLinkBuilder(metadata, hateoasEnabledConfig());

            // Assert
            assertThat(linkBuilder).doesNotContain(TAGS_BAG_ADD);
        }

        private static PropertyDescriptor relationshipProperty(
            final String fieldName, final RelationshipDescriptor.Type type, final String targetSimple,
            final RelationshipCodegen codegen) {

            final ClassName targetEntityType = ClassName.get(PACKAGE_NAME, targetSimple + "Entity");
            final ClassName targetSourceType = ClassName.get(PACKAGE_NAME, targetSimple);
            final RelationshipDescriptor rel
                = new RelationshipDescriptor(new RelationshipKind(type, targetEntityType, targetSourceType),
                    new RelationshipMapping(false, "", fieldName, false),
                    new RelationshipPersistence(false, List.of(), "", false), codegen);
            return new PropertyDescriptor(fieldName, targetEntityType, List.of(), false, false, false, rel);
        }

        private static String generateLinkBuilder(final EntityMetadata metadata, final QueryConfig queryConfig) {

            final List<JavaFile> files
                = createOrchestrator().generateAll(metadata, EntityJpaDetections.empty(), queryConfig);
            return files.stream()
                .map(JavaFile::toString)
                .filter(src -> src.contains(LINK_BUILDER_CLASS_MARKER))
                .findFirst()
                .orElseThrow();
        }

        private static QueryConfig hateoasEnabledConfig() {

            return new QueryConfig(PACKAGE_NAME, ENTITY_NAME, List.of(), List.of(), List.of(), false, false, false,
                Set.of(), Set.of(), true, false, false);
        }

        private static String generateController(final EntityMetadata metadata, final QueryConfig queryConfig) {

            final List<JavaFile> files
                = createOrchestrator().generateAll(metadata, EntityJpaDetections.empty(), queryConfig);
            return files.stream()
                .map(JavaFile::toString)
                .filter(src -> src.contains(CONTROLLER_CLASS_MARKER))
                .findFirst()
                .orElseThrow();
        }
    }
}

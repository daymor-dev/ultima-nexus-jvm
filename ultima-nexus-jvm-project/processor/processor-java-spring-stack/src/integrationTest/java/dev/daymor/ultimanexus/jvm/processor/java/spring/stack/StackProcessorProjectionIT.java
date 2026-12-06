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

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.daymor.ultimanexus.jvm.processor.common.testing.CompilationPaths;
import dev.daymor.ultimanexus.jvm.processor.common.testing.CompilationResult;
import dev.daymor.ultimanexus.jvm.processor.common.testing.ProcessorCompilation;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for {@link ProjectionPrecondition} run through
 * the real Java compiler: a valid {@code @Queryable(projections =
 * {...})} entity raises no projection error and generation
 * proceeds, and each contract violation produces the expected
 * compiler error.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings("PMD.TooManyMethods")
class StackProcessorProjectionIT {

    /** Runs only the stack processor, processing without compiling. */
    private static final ProcessorCompilation STACK = ProcessorCompilation.of(StackProcessor.class);

    /** Test package path. */
    private static final String PKG_PATH = "test/model";

    /** Java file extension. */
    private static final String JAVA = ".java";

    /** Fixture entity simple name. */
    private static final String COMPANY = "Company";

    /** Generated-entity simple name for the fixture entity. */
    private static final String COMPANY_ENTITY = "CompanyEntity";

    /** Prefix every {@link ProjectionPrecondition} diagnostic starts with. */
    private static final String PROJECTION_ERROR_PREFIX = "Projection type '";

    /** Package + UUID import shared by every fixture source. */
    private static final String SOURCE_HEADER = "package test.model;\n\nimport java.util.UUID;\n";

    /** {@code Identifiable} import. */
    private static final String IDENTIFIABLE_IMPORT
        = "import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;\n";

    /** {@code Projection} import. */
    private static final String PROJECTION_IMPORT
        = "import dev.daymor.ultimanexus.jvm.application.contract.projection.Projection;\n";

    /** {@code compareTo} body shared by the {@code Identifiable} fixtures. */
    private static final String COMPARE_TO
        = "    @Override\n    public int compareTo(final Identifiable<UUID> o) {\n        return 0;\n    }\n";

    /** Opening of a top-level public record declaration. */
    private static final String RECORD_DECL = "\npublic record ";

    /** The {@code @Queryable} opening of a filterable fixture, followed by the projection class names. */
    private static final String FILTERABLE_PROJECTIONS_OPEN = "@Queryable(filterable = true, projections = { ";

    /** The line an owned fixture adds its annotations after. */
    private static final String GENERATE_STACK_LINE = "\n@GenerateStack\n";

    /** The ownership and DTO annotations an owned fixture adds before {@code @Queryable}. */
    private static final String OWNED_ANNOTATIONS = "@OwnedBy(\"owner\")\n@GenerateDto(mode = GenerateDtoMode.SINGLE)\n"
        + "@Patch(value = PatchStrategy.MERGE_PATCH, allowed = {PatchStrategy.MERGE_PATCH})\n";

    /** Projection record simple name used by the valid-fixture tests. */
    private static final String SUMMARY = "CompanySummary";

    /** Canonical-constructor components of the {@link #SUMMARY} fixture. */
    private static final String SCALAR_COMPONENTS = "UUID id, String name";

    /** Generic type-argument triple every projected superinterface is parameterised on. */
    private static final String TYPE_ARGS = "<UUID, CompanyEntity, CompanySummary>";

    /**
     * Generic type-argument quadruple for the {@code FindById} MVC / adapter shapes that split inbound and adapted ids.
     */
    private static final String TYPE_ARGS_MVC_FIND_BY_ID = "<UUID, UUID, CompanyEntity, CompanySummary>";

    /**
     * Generic type-argument quadruple for the canonical {@code FindAll} adapter contracts ending in
     * {@code ResponseEntity<?>}.
     */
    private static final String TYPE_ARGS_ADAPTER_FIND_ALL = "<UUID, CompanyEntity, CompanySummary, ResponseEntity<?>>";

    /** Generic type-argument quintuple for the canonical {@code FindById} adapter contract. */
    private static final String TYPE_ARGS_ADAPTER_FIND_BY_ID
        = "<UUID, UUID, CompanyEntity, CompanySummary, ResponseEntity<?>>";

    /** Generated-repository class-name suffix shared by the assertions. */
    private static final String REPOSITORY_SUFFIX = "Repository";

    /** Generated-repository-impl class-name suffix shared by the assertions. */
    private static final String REPOSITORY_IMPL_SUFFIX = REPOSITORY_SUFFIX + "Impl";

    /** Generated-service class-name suffix shared by the assertions. */
    private static final String SERVICE_SUFFIX = "Service";

    /** Generated-input-adapter class-name suffix shared by the assertions. */
    private static final String INPUT_ADAPTER_SUFFIX = "InputAdapter";

    /** Generated-controller class-name suffix shared by the assertions. */
    private static final String CONTROLLER_SUFFIX = "Controller";

    /** {@code @GetMapping("/summaries")} assertion fragment shared by the controller assertions. */
    private static final String GET_MAPPING_SUMMARIES = "@GetMapping(\"/summaries\")";

    /** Output-port {@code FindAllFiltered} class-name fragment shared by the filter assertions. */
    private static final String OUTPUT_PORT_FIND_ALL_FILTERED = "OutputPortFindAllFilteredProjected";

    /** Closing fragment shared by every {@code @Queryable(projections = ...)} declaration in fixtures. */
    private static final String PROJECTION_CLOSE = ".class })";

    /** Common JSpecify {@code @Nullable} import line. */
    private static final String NULLABLE_IMPORT = "import org.jspecify.annotations.Nullable;\n";

    /** Common {@code @Filter} annotation import line. */
    private static final String FILTER_IMPORT = "import dev.daymor.ultimanexus.jvm.annotation.Filter;\n";

    /** Common {@code @GenerateStack} annotation import line. */
    private static final String GENERATE_CRUD_IMPORT = "import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;\n";

    /** Common {@code @Queryable} annotation import line. */
    private static final String QUERYABLE_IMPORT = "import dev.daymor.ultimanexus.jvm.annotation.Queryable;\n";

    /** Common {@code @Relationship} annotation import line. */
    private static final String RELATIONSHIP_IMPORT = "import dev.daymor.ultimanexus.jvm.annotation.Relationship;\n";

    /** Common {@code RelationshipFeature} import line. */
    private static final String RELATIONSHIP_FEATURE_IMPORT
        = "import dev.daymor.ultimanexus.jvm.annotation.RelationshipFeature;\n";

    /** Common {@code @Filter(traversable = true)} fixture line. */
    private static final String FILTER_TRAVERSABLE_LINE = "    @Filter(traversable = true)\n";

    /** Common closing fragment of every {@code Identifiable<UUID>} record body in fixtures. */
    private static final String IDENTIFIABLE_RECORD_OPEN = ") implements Identifiable<UUID> {\n\n";

    /** Common {@code @Queryable(filterable = true)} annotation header used by multi-entity fixtures. */
    private static final String FILTERABLE_QUERYABLE_HEADER = GENERATE_STACK_LINE + "@Queryable(filterable = true)";

    /** Common closing brace + newline shared by every record-source fixture. */
    private static final String RECORD_CLOSE = "}\n";

    /** Spring {@code @Configuration} class-level annotation literal shared by the bean-config assertions. */
    private static final String CONFIGURATION_ANNOTATION = "@Configuration";

    /** Spring {@code @Bean} method-level annotation literal shared by the bean-config assertions. */
    private static final String BEAN_ANNOTATION = "@Bean";

    /** Generated {@code CompanyController} class simple name shared by the on-the-fly weave assertions. */
    private static final String COMPANY_CONTROLLER = "CompanyController";

    /** Find-by-id on-the-fly superinterface fragment expected on the generated controller. */
    private static final String FIND_BY_ID_ON_THE_FLY = "MvcControllerFindByIdOnTheFlyProjected<UUID, CompanyEntity>";

    /** Unfiltered find-all on-the-fly superinterface fragment expected on the generated controller. */
    private static final String FIND_ALL_ON_THE_FLY = "MvcControllerFindAllOnTheFlyProjected<UUID, CompanyEntity>";

    /** Method body literal returning the entity class for the on-the-fly model-class getter. */
    private static final String RETURN_COMPANY_ENTITY_CLASS = "return CompanyEntity.class";

    /** Multi-hop fixture root entity simple name. */
    private static final String DEPARTMENT = "Department";

    /** Multi-hop fixture projection record simple name. */
    private static final String DEPARTMENT_SUMMARY = "DepartmentSummary";

    /** Multi-hop fixture leaf entity simple name. */
    private static final String COUNTRY = "Country";

    /** Multi-hop fixture {@link #DEPARTMENT_SUMMARY} record body shared by every test that compiles the chain. */
    private static final String DEPARTMENT_SUMMARY_RECORD_BODY
        = "(UUID id, String companyHeadquartersName) implements Projection<DepartmentEntity> {}\n";

    @Test
    @DisplayName("Valid scalar projection raises no projection error and generation proceeds")
    void shouldAcceptValidScalarProjection(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        writeSource(paths, COMPANY, entitySource(SUMMARY));
        writeSource(paths, SUMMARY, projectionRecord(SUMMARY, SCALAR_COMPONENTS));

        final List<String> errors = compile(paths).errors();

        assertThat(errors).noneMatch(m -> m.startsWith(PROJECTION_ERROR_PREFIX));
        assertThat(paths.generatedDir().resolve(PKG_PATH + "/" + COMPANY_ENTITY + JAVA)).exists();
    }

    @Test
    @DisplayName("Valid projection generates the Criteria-based stack: repository, repository impl, service,"
        + " input adapter, controller")
    void shouldGenerateProjectionStack(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        writeSource(paths, COMPANY, entitySource(SUMMARY));
        writeSource(paths, SUMMARY, projectionRecord(SUMMARY, SCALAR_COMPONENTS));

        compile(paths);

        assertThat(generatedSource(paths, SUMMARY + REPOSITORY_SUFFIX)).contains("@Repository")
            .contains("interface CompanySummaryRepository")
            .contains("org.springframework.data.repository.Repository<CompanyEntity, UUID>")
            .contains("OutputPortFindByIdProjected" + TYPE_ARGS)
            .contains("OutputPortFindAllProjected" + TYPE_ARGS);

        assertThat(generatedSource(paths, SUMMARY + REPOSITORY_IMPL_SUFFIX))
            .contains("class CompanySummaryRepositoryImpl implements OutputPortFindByIdProjected" + TYPE_ARGS)
            .contains("private static final ProjectionPlan"
                + TYPE_ARGS
                + " PLAN = new ProjectionPlan<>("
                + "CompanyEntity.class, CompanySummary.class, List.of(\"c.id\", \"c.name\"), Set.of())")
            .contains("@PersistenceContext")
            .contains("private final EntityManager entityManager")
            .contains("public Optional<CompanySummary> findByIdProjected(final UUID id)")
            .contains("return ProjectionCriteriaSupport.findById(entityManager, PLAN, id, null)")
            .contains("public Page<CompanySummary> findAllProjected(final FindAllQuery<CompanyEntity> query)")
            .contains("return ProjectionCriteriaSupport.findAll(entityManager, PLAN, null, null, query)");

        assertThat(generatedSource(paths, SUMMARY + SERVICE_SUFFIX))
            .contains("class CompanySummaryService implements ServiceFindByIdProjected" + TYPE_ARGS)
            .contains("private final CompanySummaryRepository companySummaryRepository")
            .contains(RETURN_COMPANY_ENTITY_CLASS);

        assertThat(generatedSource(paths, SUMMARY + INPUT_ADAPTER_SUFFIX))
            .contains("class CompanySummaryInputAdapter implements InputAdapterFindByIdProjected"
                + TYPE_ARGS_ADAPTER_FIND_BY_ID)
            .contains("InputAdapterFindAllProjected" + TYPE_ARGS_ADAPTER_FIND_ALL)
            .contains("private final CompanySummaryService companySummaryService")
            .contains("findByIdProjectedInputAdapters(")
            .contains("findByIdProjectedOutputAdapters(")
            .contains("findAllProjectedOutputAdapters(")
            .contains("return Adaptable.identity()")
            .contains("return ResponseEntityAdapter.ok()");

        assertThat(generatedSource(paths, SUMMARY + CONTROLLER_SUFFIX)).contains("@RequestMapping(\"/companies\")")
            .contains(
                "class CompanySummaryController implements MvcControllerFindByIdProjected" + TYPE_ARGS_MVC_FIND_BY_ID)
            .contains("MvcControllerFindAllProjected" + TYPE_ARGS)
            .contains("@GetMapping(\"/{id}/summary\")")
            .contains(GET_MAPPING_SUMMARIES)
            .contains("return MvcControllerFindByIdProjected.super.findByIdProjected(id)")
            .contains("return MvcControllerFindAllProjected.super.findAllProjected(query)")
            .doesNotContain("findAllProjected(filter, query)");
    }

    @Test
    @DisplayName("A projection on an @OwnedBy entity compiles and reads through the entity's read predicate")
    void shouldNarrowProjectionStackOfOwnedEntity(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        writeSource(paths, COMPANY, ownedEntitySource(SUMMARY));
        writeSource(paths, SUMMARY, projectionRecord(SUMMARY, SCALAR_COMPONENTS));

        final List<String> errors = compile(paths).errors();

        assertThat(errors).noneMatch(m -> m.startsWith(PROJECTION_ERROR_PREFIX)
            || m.contains("@OwnedBy")
            || m.contains("toBuilder")
            || m.contains("@Patch"));
        assertThat(generatedSource(paths, "persistence/" + SUMMARY + REPOSITORY_IMPL_SUFFIX))
            .contains(
                "ProjectionCriteriaSupport.findById(entityManager, PLAN, id, CompanyOwnershipSpec.requireReadable())")
            .contains("ProjectionCriteriaSupport.findAll(entityManager, PLAN, spec, "
                + "CompanyOwnershipSpec.requireReadable(), query)");
    }

    @Test
    @DisplayName("Filterable projection wires the OutputPortFindAllFilteredProjected chain and adds a typed-filter"
        + " controller method")
    void shouldGenerateFilterableProjectionStack(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        writeSource(paths, COMPANY, filterableEntitySource(SUMMARY));
        writeSource(paths, SUMMARY, projectionRecord(SUMMARY, SCALAR_COMPONENTS));

        compile(paths);

        assertThat(generatedSource(paths, SUMMARY + REPOSITORY_SUFFIX))
            .contains(OUTPUT_PORT_FIND_ALL_FILTERED + TYPE_ARGS);

        assertThat(generatedSource(paths, SUMMARY + REPOSITORY_IMPL_SUFFIX))
            .contains("class CompanySummaryRepositoryImpl")
            .contains(OUTPUT_PORT_FIND_ALL_FILTERED + TYPE_ARGS)
            .contains("public Page<CompanySummary> findAllProjected(final FilterRequest filter,")
            .contains("new FilterSpecificationBuilder<CompanyEntity>(CompanyInverseRegistry.INSTANCE)"
                + ".build(filter, null, query.order())")
            .contains("return ProjectionCriteriaSupport.findAll(entityManager, PLAN, spec, null, query)");

        assertThat(generatedSource(paths, SUMMARY + INPUT_ADAPTER_SUFFIX))
            .contains("InputAdapterFindAllFilteredProjected" + TYPE_ARGS_ADAPTER_FIND_ALL);

        assertThat(generatedSource(paths, SUMMARY + CONTROLLER_SUFFIX))
            .contains("MvcControllerFindAllFilteredProjected" + TYPE_ARGS)
            .contains(GET_MAPPING_SUMMARIES)
            .contains("findAllProjected(CompanyFilterRequest filter,")
            .contains("FindAllQuery<CompanyEntity> query)")
            .contains(
                "return MvcControllerFindAllFilteredProjected.super.findAllProjected(filter.toFilterRequest(), query)");
    }

    @Test
    @DisplayName("Multi-hop projection traverses every @Filter(traversable = true) hop and emits a chained LEFT JOIN")
    void shouldGenerateMultiHopProjectionStack(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        writeSource(paths, DEPARTMENT, departmentSource(DEPARTMENT_SUMMARY));
        writeSource(paths, COMPANY, companySourceWithTraversableHeadquarters());
        writeSource(paths, COUNTRY, countrySource());
        writeSource(paths, DEPARTMENT_SUMMARY,
            SOURCE_HEADER + PROJECTION_IMPORT + RECORD_DECL + DEPARTMENT_SUMMARY + DEPARTMENT_SUMMARY_RECORD_BODY);

        compile(paths);

        assertThat(generatedSource(paths, DEPARTMENT_SUMMARY + REPOSITORY_IMPL_SUFFIX))
            .contains("private static final ProjectionPlan<UUID, DepartmentEntity, DepartmentSummary> PLAN")
            .contains("DepartmentEntity.class")
            .contains("DepartmentSummary.class")
            .contains("List.of(\"c.id\", \"company.headquarters.name\")")
            .contains("Set.of(\"company\", \"company.headquarters\")");
    }

    @Test
    @DisplayName("Generated {Entity}ProjectionLeafRegistryConfig exposes a @Bean ProjectionLeafRegistryHolder<{Entity}>"
        + " pairing the entity class with its leaf-registry INSTANCE constant")
    void shouldGenerateProjectionLeafRegistryHolderBean(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        writeSource(paths, COMPANY, entitySource(SUMMARY));
        writeSource(paths, SUMMARY, projectionRecord(SUMMARY, SCALAR_COMPONENTS));

        compile(paths);

        assertThat(generatedSource(paths, "CompanyProjectionLeafRegistryConfig")).contains(CONFIGURATION_ANNOTATION)
            .contains("public class CompanyProjectionLeafRegistryConfig")
            .contains(BEAN_ANNOTATION)
            .contains("public ProjectionLeafRegistryHolder<CompanyEntity> companyProjectionLeafRegistryHolder()")
            .contains("return new ProjectionLeafRegistryHolder<>("
                + "CompanyEntity.class, CompanyProjectionLeafRegistry.INSTANCE)");
    }

    @Test
    @DisplayName("@Queryable entity weaves the on-the-fly ?fields= surface into the generated {Entity}Controller"
        + " — find-by-id + unfiltered find-all variants when filterable = false")
    void shouldWeaveOnTheFlyControllerSurface(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        writeSource(paths, COMPANY, entitySource(SUMMARY));
        writeSource(paths, SUMMARY, projectionRecord(SUMMARY, SCALAR_COMPONENTS));

        compile(paths);

        assertThat(generatedSource(paths, COMPANY_CONTROLLER)).contains(FIND_BY_ID_ON_THE_FLY)
            .contains(FIND_ALL_ON_THE_FLY)
            .doesNotContain("MvcControllerFindAllFilteredOnTheFlyProjected")
            .contains("private final OnTheFlyProjectionResolver onTheFlyProjectionResolver")
            .contains("private final ProjectionLeafRegistries projectionLeafRegistries")
            .contains("private final EntityManager onTheFlyProjectedEntityManager")
            .doesNotContain("OnTheFlyFilterSpecBuilder")
            .contains("public OnTheFlyProjectionResolver getOnTheFlyProjectionResolver()")
            .contains("public ProjectionLeafRegistries getProjectionLeafRegistries()")
            .contains("public EntityManager getOnTheFlyProjectedEntityManager()")
            .contains("public Class<CompanyEntity> getOnTheFlyProjectedModelClass()")
            .contains(RETURN_COMPANY_ENTITY_CLASS);
    }

    @Test
    @DisplayName("@Queryable(filterable = true) weaves the filtered on-the-fly variant + emits the per-entity"
        + " OnTheFlyFilterSpecBuilder @Bean")
    void shouldWeaveFilteredOnTheFlyControllerSurface(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        writeSource(paths, COMPANY, filterableEntitySource(SUMMARY));
        writeSource(paths, SUMMARY, projectionRecord(SUMMARY, SCALAR_COMPONENTS));

        compile(paths);

        assertThat(generatedSource(paths, COMPANY_CONTROLLER)).contains(FIND_BY_ID_ON_THE_FLY)
            .contains("MvcControllerFindAllFilteredOnTheFlyProjected<CompanyFilterRequest, UUID, CompanyEntity>")
            .doesNotContain(FIND_ALL_ON_THE_FLY)
            .contains("private final OnTheFlyFilterSpecBuilder<CompanyEntity> onTheFlyFilterSpecBuilder")
            .contains("public OnTheFlyFilterSpecBuilder<CompanyEntity> getOnTheFlyFilterSpecBuilder()");

        assertThat(generatedSource(paths, "CompanyOnTheFlyFilterSpecBuilderConfig")).contains(CONFIGURATION_ANNOTATION)
            .contains("public class CompanyOnTheFlyFilterSpecBuilderConfig")
            .contains(BEAN_ANNOTATION)
            .contains("public OnTheFlyFilterSpecBuilder<CompanyEntity> companyOnTheFlyFilterSpecBuilder()")
            .contains("final FilterSpecificationBuilder<CompanyEntity> builder = "
                + "new FilterSpecificationBuilder<>(CompanyInverseRegistry.INSTANCE)")
            .contains("return (filter, order) -> builder.build(filter, null, order)");
    }

    @Test
    @DisplayName("Generated {Entity}ProjectionLeafRegistry carries the camelConcat name → (selectExpression, joinPaths)"
        + " entries for direct leaves and multi-hop traversable paths")
    void shouldGenerateProjectionLeafRegistry(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        writeSource(paths, DEPARTMENT, departmentSource(DEPARTMENT_SUMMARY));
        writeSource(paths, COMPANY, companySourceWithTraversableHeadquarters());
        writeSource(paths, COUNTRY, countrySource());
        writeSource(paths, DEPARTMENT_SUMMARY,
            SOURCE_HEADER + PROJECTION_IMPORT + RECORD_DECL + DEPARTMENT_SUMMARY + DEPARTMENT_SUMMARY_RECORD_BODY);

        compile(paths);

        assertThat(generatedSource(paths, "DepartmentProjectionLeafRegistry"))
            .contains("public final class DepartmentProjectionLeafRegistry")
            .contains("public static final ProjectionLeafRegistry INSTANCE")
            .contains("Map.entry(\"id\", new ProjectionLeafRegistry.Registration(\"c.id\", Set.of()))")
            .contains("Map.entry(\"name\", new ProjectionLeafRegistry.Registration(\"c.name\", Set.of()))")
            .contains("Map.entry(\"companyId\", new ProjectionLeafRegistry.Registration(\"c.company.id\", Set.of()))")
            .contains("Map.entry(\"companyHeadquartersName\","
                + " new ProjectionLeafRegistry.Registration(\"company.headquarters.name\","
                + " Set.of(\"company\", \"company.headquarters\")))")
            .contains("private DepartmentProjectionLeafRegistry()");
    }

    @Test
    @DisplayName("Interface projection is rejected — must be a record")
    void shouldRejectInterfaceProjection(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final String name = "CompanyView";
        writeSource(paths, COMPANY, entitySource(name));
        writeSource(paths, name,
            SOURCE_HEADER
                + PROJECTION_IMPORT
                + "\npublic interface "
                + name
                + " extends Projection<"
                + COMPANY_ENTITY
                + "> {\n\n    UUID id();\n\n    String name();\n}\n");

        assertThat(compile(paths).errors())
            .anyMatch(m -> m.startsWith(PROJECTION_ERROR_PREFIX) && m.contains("must be a Java record"));
    }

    @Test
    @DisplayName("Projection implementing Projection of the wrong source type is rejected")
    void shouldRejectProjectionOfWrongSource(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final String name = "CompanyMisaimed";
        final String nestedOther = "    record Other(UUID id) implements Identifiable<UUID> {\n\n"
            + "        @Override\n        public UUID getId() {\n            return id;\n        }\n\n"
            + "        @Override\n        public int compareTo(final Identifiable<UUID> o) {\n"
            + "            return 0;\n        }\n    }\n";
        writeSource(paths, COMPANY, entitySource(name));
        writeSource(paths, name,
            SOURCE_HEADER
                + PROJECTION_IMPORT
                + IDENTIFIABLE_IMPORT
                + RECORD_DECL
                + name
                + "(UUID id, String name) implements Projection<"
                + name
                + ".Other> {\n\n"
                + nestedOther
                + RECORD_CLOSE);

        assertThat(compile(paths).errors()).anyMatch(m -> m.startsWith(PROJECTION_ERROR_PREFIX)
            && m.contains("must implement Projection<test.model." + COMPANY_ENTITY + ">"));
    }

    @Test
    @DisplayName("Projection naming an unknown field is rejected")
    void shouldRejectProjectionWithUnknownField(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final String name = "CompanyBad";
        writeSource(paths, COMPANY, entitySource(name));
        writeSource(paths, name, projectionRecord(name, "UUID id, String bogus"));

        assertThat(compile(paths).errors()).anyMatch(m -> m.startsWith(PROJECTION_ERROR_PREFIX)
            && m.contains("bogus")
            && m.contains("does not match any projectable field"));
    }

    private static String entitySource(final String projectionSimpleName) {

        return entitySourceWithQueryable("@Queryable(projections = { " + projectionSimpleName + PROJECTION_CLOSE);
    }

    private static String ownedEntitySource(final String projectionSimpleName) {

        return filterableEntitySource(projectionSimpleName)
            .replace(QUERYABLE_IMPORT,
                QUERYABLE_IMPORT
                    + "import dev.daymor.ultimanexus.jvm.annotation.OwnedBy;\n"
                    + "import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;\n"
                    + "import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;\n"
                    + "import dev.daymor.ultimanexus.jvm.annotation.Patch;\n"
                    + "import dev.daymor.ultimanexus.jvm.annotation.PatchStrategy;\n")
            .replace(GENERATE_STACK_LINE, GENERATE_STACK_LINE + OWNED_ANNOTATIONS)
            .replace("String name\n", "String name,\n    @Nullable String owner\n");
    }

    private static String filterableEntitySource(final String projectionSimpleName) {

        return entitySourceWithQueryable(FILTERABLE_PROJECTIONS_OPEN + projectionSimpleName + PROJECTION_CLOSE);
    }

    private static String departmentSource(final String projectionSimpleName) {

        return SOURCE_HEADER
            + NULLABLE_IMPORT
            + FILTER_IMPORT
            + GENERATE_CRUD_IMPORT
            + QUERYABLE_IMPORT
            + RELATIONSHIP_IMPORT
            + RELATIONSHIP_FEATURE_IMPORT
            + IDENTIFIABLE_IMPORT
            + GENERATE_STACK_LINE
            + FILTERABLE_PROJECTIONS_OPEN
            + projectionSimpleName
            + PROJECTION_CLOSE
            + RECORD_DECL
            + "Department(\n    @Nullable UUID id,\n    String name,\n"
            + FILTER_TRAVERSABLE_LINE
            + "    @Relationship(generate = RelationshipFeature.FIND) @Nullable Company company\n"
            + IDENTIFIABLE_RECORD_OPEN
            + COMPARE_TO
            + RECORD_CLOSE;
    }

    private static String companySourceWithTraversableHeadquarters() {

        return SOURCE_HEADER
            + NULLABLE_IMPORT
            + FILTER_IMPORT
            + GENERATE_CRUD_IMPORT
            + QUERYABLE_IMPORT
            + RELATIONSHIP_IMPORT
            + RELATIONSHIP_FEATURE_IMPORT
            + IDENTIFIABLE_IMPORT
            + FILTERABLE_QUERYABLE_HEADER
            + RECORD_DECL
            + "Company(\n    @Nullable UUID id,\n    String name,\n"
            + FILTER_TRAVERSABLE_LINE
            + "    @Relationship(generate = RelationshipFeature.FIND) @Nullable Country headquarters\n"
            + IDENTIFIABLE_RECORD_OPEN
            + COMPARE_TO
            + RECORD_CLOSE;
    }

    private static String countrySource() {

        return SOURCE_HEADER
            + NULLABLE_IMPORT
            + GENERATE_CRUD_IMPORT
            + QUERYABLE_IMPORT
            + IDENTIFIABLE_IMPORT
            + FILTERABLE_QUERYABLE_HEADER
            + RECORD_DECL
            + "Country(\n    @Nullable UUID id,\n    String name\n"
            + IDENTIFIABLE_RECORD_OPEN
            + COMPARE_TO
            + RECORD_CLOSE;
    }

    private static String entitySourceWithQueryable(final String queryable) {

        return SOURCE_HEADER
            + NULLABLE_IMPORT
            + GENERATE_CRUD_IMPORT
            + QUERYABLE_IMPORT
            + IDENTIFIABLE_IMPORT
            + GENERATE_STACK_LINE
            + queryable
            + RECORD_DECL
            + COMPANY
            + "(\n    @Nullable UUID id,\n    String name\n"
            + IDENTIFIABLE_RECORD_OPEN
            + COMPARE_TO
            + RECORD_CLOSE;
    }

    private static String projectionRecord(final String name, final String components) {

        return SOURCE_HEADER
            + PROJECTION_IMPORT
            + RECORD_DECL
            + name
            + "("
            + components
            + ") implements Projection<"
            + COMPANY_ENTITY
            + "> {}\n";
    }

    private static void writeSource(final CompilationPaths paths, final String name, final String source)
        throws IOException {

        paths.writeSource(PKG_PATH + "/" + name + JAVA, source);
    }

    private static String generatedSource(final CompilationPaths paths, final String name) throws IOException {

        final String relativePath = PKG_PATH + "/" + name + JAVA;
        assertThat(paths.generated(relativePath)).exists();
        return paths.readGenerated(relativePath);
    }

    private static CompilationResult compile(final CompilationPaths paths) throws IOException {

        return STACK.compileAll(paths);
    }
}

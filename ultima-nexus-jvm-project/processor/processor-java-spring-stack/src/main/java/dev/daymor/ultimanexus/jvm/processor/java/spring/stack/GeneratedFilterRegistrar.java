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

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.common.DtoTypology;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.QuerySurfaces;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.filter.SpotBugsFilterWriter;
import dev.daymor.ultimanexus.jvm.processor.common.projection.ProjectionConfig;
import dev.daymor.ultimanexus.jvm.processor.common.projection.ProjectionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfig;
import dev.daymor.ultimanexus.jvm.processor.java.graphql.GraphQlInputClassGenerator;
import dev.daymor.ultimanexus.jvm.processor.java.graphql.GraphQlSurface;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.DerivationJobGenerator;

/**
 * Registers the SpotBugs filter entries for an entity's generated siblings that
 * legitimately cannot satisfy a static-analysis rule.
 *
 * <p>
 * The projection repository implementations, the HATEOAS controller cast, the
 * filter-request custom-spec resolver, and the batch-job beans each carry a
 * finding that is inherent to the emitted shape rather than a defect: the batch
 * {@code @Bean} methods, for instance, mirror the capitalised job identity that
 * is the Spring bean name a caller references, so they cannot follow Java's
 * lowercase-first method-naming convention. Centralising the registration here
 * keeps the {@code @GenerateStack} processor focused on emission.
 * </p>
 *
 * {@snippet :
 * new GeneratedFilterRegistrar(filterWriter).register(queryConfig, projectionConfig, metadata, emissionOptions);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class GeneratedFilterRegistrar {

    /** Suffix of the generated projection repository implementation. */
    private static final String PROJECTION_REPO_SUFFIX = "RepositoryImpl";

    /** Suffix of the generated HATEOAS controller. */
    private static final String CONTROLLER_SUFFIX = "Controller";

    /** The sub-package the generated frontend peers are emitted into. */
    private static final String FRONTEND_SUBPACKAGE = ".frontend";

    /** The generated htmx controller suffix. */
    private static final String HTMX_CONTROLLER_SUFFIX = "HtmxController";

    /** The generated htmx ordered-children controller suffix. */
    private static final String HTMX_CHILDREN_SUFFIX = "HtmxChildrenController";

    /** The generated Vaadin view suffix. */
    private static final String VIEW_SUFFIX = "View";

    /** Suffix of the generated batch-job {@code @Configuration}. */
    private static final String BATCH_JOB_SUFFIX = "BatchJob";

    /** Suffix of the generated attachment write service. */
    private static final String FILE_ATTACHMENTS_SUFFIX = "FileAttachments";

    /** SpotBugs finding on the upload endpoint's compensating rethrow. */
    private static final String RUNTIME_RETHROW = "THROWS_METHOD_THROWS_RUNTIMEEXCEPTION";

    /** SpotBugs finding on the HATEOAS controller's assembler cast. */
    private static final String HATEOAS_CAST = "BC_UNCONFIRMED_CAST_OF_RETURN_VALUE";

    /** SpotBugs finding on the custom-spec resolver's static write. */
    private static final String STATIC_WRITE = "ST_WRITE_TO_STATIC_FROM_INSTANCE_METHOD";

    /**
     * SpotBugs finding on the batch-job beans. Their {@code @Bean} method names
     * deliberately mirror the capitalised job identity ({@code WaybillImport}),
     * which is the Spring bean name callers reference, so the emitted methods
     * cannot follow Java's lowercase-first convention.
     */
    private static final String BATCH_METHOD_NAMING = "NM_METHOD_NAMING_CONVENTION";

    /** The suffix the generated join entity's simple name carries. */
    private static final String ENTITY_SUFFIX = "Entity";

    /** The suffix MapStruct gives a generated mapper implementation. */
    private static final String IMPL_SUFFIX = "Impl";

    /** SpotBugs finding on an equals that compares against a persistence proxy. */
    private static final String PROXY_EQUALS = "EQ_CHECK_FOR_OPERAND_NOT_COMPATIBLE_WITH_THIS";

    /** SpotBugs finding on the generated mapper's void update method. */
    private static final String USELESS_VOID_METHOD = "UC_USELESS_VOID_METHOD";

    /** MapStruct passes an ignored record component as a known-null local. */
    private static final String KNOWN_NULL_LOAD = "NP_LOAD_OF_KNOWN_NULL_VALUE";

    /**
     * MapStruct's second null check on a source it has already returned early for.
     *
     * <p>
     * The framework sets {@code nullValueCheckStrategy = ALWAYS} because MapStruct 1.6.x does not read
     * jspecify annotations, so it cannot tell that a {@code @NullMarked} source is non-null. With that
     * setting it emits {@code if (source == null) return null;} and then guards the same parameter again
     * while reading its properties — the second check is genuinely unreachable, and SpotBugs is right to
     * say so. Neither the application nor the framework writes that code.
     * </p>
     *
     * <p>
     * Fixed upstream: MapStruct 1.7.0.Beta2 reads jspecify and skips the guard on a non-null source.
     * Only Beta releases of 1.7 exist, so this containment stays until a stable 1.7 is published and the
     * version is raised — at which point this registration and {@code nullValueCheckStrategy = ALWAYS}
     * should both be revisited, and this entry deleted.
     * </p>
     */
    private static final String REDUNDANT_NULL_CHECK = "RCN_REDUNDANT_NULLCHECK_OF_NONNULL_VALUE";

    /** The shared filter accumulator the entries are added to. */
    private final SpotBugsFilterWriter filterWriter;

    /**
     * Creates a registrar writing into the given filter accumulator.
     *
     * @param filterWriter the shared filter accumulator
     */
    GeneratedFilterRegistrar(final SpotBugsFilterWriter filterWriter) {

        this.filterWriter = filterWriter;
    }

    /**
     * Registers every filter entry the entity's generated siblings require.
     *
     * @param queryConfig      the resolved query configuration
     * @param projectionConfig the resolved projection configuration
     * @param metadata         the entity metadata
     * @param emissionOptions  the emission options carrying the batch config
     */
    void register(
        final QueryConfig queryConfig, final ProjectionConfig projectionConfig, final EntityMetadata metadata,
        final EmissionOptions emissionOptions) {

        registerGeneratedEntity(metadata);
        registerGeneratedDtoRecords(metadata);
        registerGeneratedFrontendControllers(metadata);
        DtoConfigValidator.registerGeneratedDtoMapperImplFilter(metadata, filterWriter);
        registerBatch(metadata, emissionOptions);
        registerFileController(metadata, emissionOptions);
        registerProjections(projectionConfig, metadata);

        if (queryConfig.hateoasEnabled()) {

            filterWriter.addClassWithBugPattern(
                metadata.packageName() + '.' + metadata.entitySimpleName() + CONTROLLER_SUFFIX, HATEOAS_CAST);
        }
        registerOwnershipSpec(metadata);
        registerQuery(queryConfig, metadata);
        registerGraphQlInput(metadata);
    }

    // The GraphQL input class carries the entity's collection fields as bound, and hands them to the
    // resolver unchanged — the same generated, uneditable shape as the typed filter record.
    private void registerGraphQlInput(final EntityMetadata metadata) {

        if (GraphQlInputClassGenerator.applies(metadata)) {

            filterWriter.addClass(new GraphQlSurface(metadata).inputClassName().canonicalName());
        }
    }

    /**
     * Registers the filter entries the frontend-only tier requires.
     *
     * <p>
     * An entity carrying {@code @GenerateFrontend} without {@code @GenerateStack}
     * is emitted by a separate path that produces no backend, so it reaches none
     * of the stack branches above. It still emits the DTO records, the filter
     * request and the frontend controller and view, and those trip exactly the
     * same unfixable findings on exactly the same reasoning, so they are
     * registered through the same branches rather than duplicated here.
     * </p>
     *
     * @param queryConfig the resolved query configuration
     * @param metadata    the entity metadata
     */
    void registerFrontendOnly(final QueryConfig queryConfig, final EntityMetadata metadata) {

        registerGeneratedDtoRecords(metadata);
        registerGeneratedFrontendControllers(metadata);
        registerQuery(queryConfig, metadata);
    }

    // A generated frontend controller constructor-injects its data accessor, which is what
    // EI_EXPOSE_REP2 reports on a stored collaborator. The application neither wrote the controller
    // nor can annotate it, so the exemption belongs here beside the other generated peers.
    private void registerGeneratedFrontendControllers(final EntityMetadata metadata) {

        if (!metadata.adapterPlan().hasFrontend()) {

            return;
        }
        final String frontendPackage = metadata.packageName() + FRONTEND_SUBPACKAGE;
        filterWriter.addClass(frontendPackage + '.' + metadata.entitySimpleName() + HTMX_CONTROLLER_SUFFIX);
        filterWriter.addClass(frontendPackage + '.' + metadata.entitySimpleName() + HTMX_CHILDREN_SUFFIX);
        filterWriter.addClass(frontendPackage + '.' + metadata.entitySimpleName() + VIEW_SUFFIX);
    }

    // A generated DTO record carries a collection component verbatim from the entity it mirrors, so
    // its accessor hands back the list it was given -- which is what EI_EXPOSE_REP reports. The
    // application cannot act on that: it did not write the record and cannot annotate it. Registered
    // for the same reason the generated entity is, and it was missing until an entity with a
    // collection field was first given a generated DTO.
    private void registerGeneratedDtoRecords(final EntityMetadata metadata) {

        final DtoTypology typology = metadata.naming().dtoTypology();

        if (typology.isSame()) {

            return;
        }
        final EntityMetadata.BodyTypes bodies = metadata.bodyTypes();
        filterWriter.addClass(bodies.request().canonicalName());
        filterWriter.addClass(bodies.response().canonicalName());
        final ClassName patchRequestType = bodies.patchRequest();

        if (patchRequestType != null) {

            filterWriter.addClass(patchRequestType.canonicalName());
        }
        registerGeneratedModel(typology, metadata);
    }

    // The generated application-layer model is emitted from the same source as the records above and
    // is no more editable, so a collection it necessarily hands back is the same unfixable finding.
    // Missed until an entity whose model exposes a to-many relationship was first generated, which is
    // the same shape as the DTO records being missed until one carried a collection.
    private void registerGeneratedModel(final DtoTypology typology, final EntityMetadata metadata) {

        final ClassName model = typology.domainTypeOr(metadata.entityTypeName());

        if (!model.equals(metadata.entityTypeName())) {

            filterWriter.addClass(model.canonicalName());
        }
    }

    // A generated entity holds its relationships as mutable collections because that is what a
    // persistence provider requires to manage them, so its accessors necessarily hand back the
    // live collection. Registered here rather than by scanning for a JPA annotation: an entity
    // generated for a backend that marks nothing — jOOQ — carries no annotation to scan for, and
    // would otherwise leave every such project with unfilterable findings on code it never wrote.
    private void registerGeneratedEntity(final EntityMetadata metadata) {

        filterWriter.addClass(metadata.entityTypeName().reflectionName());
        registerAggregateReferenceFields(metadata);
        registerJoinEntities(metadata);
        registerEntityMapperImpl(metadata);
    }

    // Spring Data JDBC models an association to another aggregate as an AggregateReference, which is
    // a plain interface rather than a Serializable one, while every generated entity is Serializable
    // through Identifiable. The reference holds only the related id, so it is never the thing that
    // needs serialising — but the field is not transient either, because the store must read it.
    private void registerAggregateReferenceFields(final EntityMetadata metadata) {

        if (!metadata.adapterPlan().hasJdbcOutput()) {

            return;
        }

        for (final PropertyDescriptor property: metadata.properties()) {

            if (property.isRelationship() && property.relationship().isToOne()) {

                filterWriter.addClassWithBugPattern(metadata.entityTypeName().reflectionName(), "SE_BAD_FIELD");
                return;
            }
        }
    }

    // A many-to-many the entity OWNS generates a join entity holding both sides, with the same
    // mutable-collection accessors the entity itself has. Matched on the owning side only, so the
    // inverse side does not register a class nothing emitted.
    private void registerJoinEntities(final EntityMetadata metadata) {

        for (final PropertyDescriptor property: metadata.properties()) {

            final RelationshipDescriptor relationship = property.relationship();

            if (relationship != null
                && relationship.type() == RelationshipDescriptor.Type.MANY_TO_MANY
                && relationship.mappedBy().isEmpty()) {

                final String joinEntity = metadata.packageName()
                    + '.'
                    + metadata.entitySimpleName()
                    + relationship.targetSourceType().simpleName()
                    + ENTITY_SUFFIX;
                filterWriter.addClass(joinEntity);
                // Its equals compares against a persistence proxy of the same entity, which the
                // analyser reads as comparing to an unrelated type. The base filter exempts a JPA
                // entity by its annotation, but a join entity generated for a backend that marks
                // nothing carries none, so it is named here instead.
                filterWriter.addClassWithBugPattern(joinEntity, PROXY_EQUALS);
            }
        }
    }

    // Two MapStruct shapes, not one. The update method returns void and MapStruct emits an early return
    // for a null source, which reads as a useless void method; and for every ignored target flowing into
    // a record constructor it emits `Type x = null; new Record(x, ...)`, which reads as a load of a known
    // null. The second applies to any record-shaped domain, exactly as it does to the DTO mapper.
    private void registerEntityMapperImpl(final EntityMetadata metadata) {

        final ClassName mapper = metadata.naming().dtoTypology().entityMapperType();

        if (mapper != null) {

            final String impl = mapper.canonicalName() + IMPL_SUFFIX;
            filterWriter.addClassWithBugPattern(impl, USELESS_VOID_METHOD);
            filterWriter.addClassWithBugPattern(impl, KNOWN_NULL_LOAD);
            filterWriter.addClassWithBugPattern(impl, REDUNDANT_NULL_CHECK);
        }
    }

    private void registerProjections(final ProjectionConfig projectionConfig, final EntityMetadata metadata) {

        if (projectionConfig.enabled()) {

            for (final ProjectionDescriptor descriptor: projectionConfig.projections()) {

                filterWriter.addClass(
                    metadata.packageName() + '.' + descriptor.projectionSimpleName() + PROJECTION_REPO_SUFFIX);
            }
        }
    }

    private void registerQuery(final QueryConfig queryConfig, final EntityMetadata metadata) {

        final QueryConfig effective = QuerySurfaces.effectiveConfig(metadata, queryConfig);

        if (!effective.enabled()) {

            return;
        }
        filterWriter.addClass(effective.packageName() + '.' + effective.filterRequestSimpleName());
        filterWriter.addClassWithBugPattern(effective.packageName() + '.' + effective.customSpecResolverSimpleName(),
            STATIC_WRITE);

        if (effective.aggregateEnabled() || metadata.operations().hasAggregate()) {

            filterWriter.addClass(effective.packageName() + '.' + effective.aggregateRequestSimpleName());
        }
    }

    // Same static-holder shape as the custom-spec resolver, and the same reason it is safe: a generated
    // repository is an interface whose customSpec() takes no arguments, so it cannot reach an injected
    // bean. Emitted for every owned entity, with or without a filter chain.
    private void registerOwnershipSpec(final EntityMetadata metadata) {

        if (metadata.owned()) {

            filterWriter.addClassWithBugPattern(
                metadata.packageName() + '.' + metadata.entitySimpleName() + OwnershipSpecResolverGenerator.SUFFIX,
                STATIC_WRITE);
        }
    }

    // The generated attachment service takes back what an upload wrote when a later write fails, then
    // rethrows the original failure so the caller still learns why the upload failed. Rethrowing a
    // RuntimeException is what THROWS_METHOD_THROWS_RUNTIMEEXCEPTION reports, and the application neither
    // wrote the service nor can annotate it. A derived attachment has no service: nothing uploads to it. An
    // attachment derived in the background has a generated job handler instead, which takes back what a failed
    // derivation wrote and rethrows for the same reason.
    private void registerFileController(final EntityMetadata metadata, final EmissionOptions emissionOptions) {

        for (final StoreFileConfig attachment: emissionOptions.storeFileConfigs()) {

            if (attachment.isUploadable()) {

                filterWriter.addClassWithBugPattern(metadata.packageName()
                    + '.'
                    + FileStorageCoordinator.qualifiedEntityName(metadata, attachment)
                    + FILE_ATTACHMENTS_SUFFIX, RUNTIME_RETHROW);
            }

            if (attachment.role().isDerivedInBackground()) {

                final String stem = FileStorageCoordinator.qualifiedEntityName(metadata, attachment);
                filterWriter.addClassWithBugPattern(
                    DerivationJobGenerator.handlerType(metadata.packageName(), stem).canonicalName(), RUNTIME_RETHROW);
            }
        }
    }

    private void registerBatch(final EntityMetadata metadata, final EmissionOptions emissionOptions) {

        if (emissionOptions.batchConfig().enabled()) {

            filterWriter.addClassWithBugPattern(
                metadata.packageName() + '.' + metadata.entitySimpleName() + BATCH_JOB_SUFFIX, BATCH_METHOD_NAMING);
        }
    }
}

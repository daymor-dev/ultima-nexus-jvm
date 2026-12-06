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

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.JavaFile;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.DtoTarget;
import dev.daymor.ultimanexus.jvm.processor.common.DtoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.DtoMembership;
import dev.daymor.ultimanexus.jvm.processor.common.DtoTypology;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.IdBridgeInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.SourceAdapterPlanReader;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.DtoTypologyFactory;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.RelatedResponseComponents;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.RelatedResponseTypes;
import dev.daymor.ultimanexus.jvm.processor.common.security.RestrictedFieldConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.WriteGatedRequestFields;
import dev.daymor.ultimanexus.jvm.processor.java.dto.CompiledJsonAnnotator;
import dev.daymor.ultimanexus.jvm.processor.java.dto.DtoRecordGenerator;
import dev.daymor.ultimanexus.jvm.processor.java.dto.FlattenedGroup;
import dev.daymor.ultimanexus.jvm.processor.java.dto.MapperInterfaceGenerator;
import dev.daymor.ultimanexus.jvm.processor.java.dto.MapperMethodSpec;
import dev.daymor.ultimanexus.jvm.processor.java.dto.ModelImplGenerator;
import dev.daymor.ultimanexus.jvm.processor.java.dto.ReferenceMapping;
import dev.daymor.ultimanexus.jvm.processor.java.dto.VersionPublishing;
import dev.daymor.ultimanexus.jvm.processor.java.spring.openapi.JavadocSchemaEnricher;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Writes the DTO record(s) + the two MapStruct mapper interfaces
 * (Domain↔Dto and Domain↔Entity) for a given entity in
 * {@code SINGLE} or {@code SPLIT} mode.
 *
 * <p>
 * A no-op when {@code metadata.naming().dtoTypology().isSame()}
 * — NONE-mode entities have no DTO artefacts.
 * </p>
 *
 * <p>
 * In SINGLE mode one unified {@code {Entity}Dto} record is
 * emitted, the Domain↔Dto mapper holds one Domain↔Dto spec, and
 * the Domain↔Entity mapper holds one Domain↔Entity spec. In SPLIT
 * mode two or three records are emitted (Request, Response, and
 * PatchRequest when {@code @Patch} is present), the Domain↔Dto
 * mapper holds two or three counterpart specs (Response read,
 * Request write, optional PatchRequest patch), and the
 * Domain↔Entity mapper is unchanged.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings({
    "PMD.ExcessiveImports", "PMD.CouplingBetweenObjects"
})
final class DtoArtefactWriter {

    /** JavaPoet template constructing a wrapper from a single accessed inner value. */
    private static final String WRAP_FROM_ACCESSOR = "new $T($N.$N())";

    /** Method name shared by every reverse direction into Domain. */
    private static final String TO_DOMAIN_METHOD = "toDomain";

    /** Method name for the Domain↔Dto forward direction (SINGLE mode). */
    private static final String TO_DTO_METHOD = DtoTypology.TO_DTO_METHOD;

    /** Method name for the Domain↔Response forward direction (SPLIT mode). */
    private static final String TO_RESPONSE_METHOD = DtoTypology.TO_RESPONSE_METHOD;

    /** Method name for the Domain↔Entity forward direction. */
    private static final String TO_ENTITY_METHOD = "toEntity";

    /** Method name for the Domain→Entity in-place merge (managed update). */
    private static final String PATCH_ENTITY_METHOD = "patch";

    /** The canonical processor name embedded in {@code @Generated}. */
    private final String processorName;

    /** The response record each related entity declares, for retyping to-one components. */
    private final RelatedResponseTypes relatedResponseTypes;

    /**
     * Creates a new artefact writer.
     *
     * @param processorName the canonical name of the invoking
     *                      processor, embedded in
     *                      {@code @Generated}
     */
    DtoArtefactWriter(final String processorName) {

        this(processorName, RelatedResponseTypes.empty());
    }

    /**
     * Creates a new artefact writer that retypes to-one response
     * components to the related entity's own response record.
     *
     * @param processorName        the canonical name of the invoking
     *                             processor, embedded in
     *                             {@code @Generated}
     * @param relatedResponseTypes the response record each related
     *                             entity declares; {@link
     *                             RelatedResponseTypes#empty()}
     *                             leaves every component as declared
     */
    DtoArtefactWriter(final String processorName, final RelatedResponseTypes relatedResponseTypes) {

        this.processorName = processorName;
        this.relatedResponseTypes = relatedResponseTypes;
    }

    /**
     * Writes the DTO record(s) + the two mapper interfaces for
     * SINGLE or SPLIT mode. No-op for NONE mode (typology is
     * {@link DtoTypology#SAME}).
     *
     * @param environment the environment the artefacts are written
     *                    through, and a missing-{@code toBuilder()}
     *                    domain is reported through when
     *                    {@code @Patch(MERGE_DTO)} is active
     * @param metadata    the entity metadata
     * @param dtoConfig   the resolved {@code @GenerateDto} config
     * @param sourceType  the user-annotated source type
     * @param bulkConfig  the resolved bulk configuration; with the
     *                    entity's PATCH-by-id operation it tells
     *                    whether a patch applier is generated, so
     *                    the {@code MERGE_DTO} builder check fires
     *                    only then
     */
    void write(
        final SourceEnvironment environment, final EntityMetadata metadata, final DtoConfig dtoConfig,
        final SourceType sourceType, final BulkConfig bulkConfig) {

        final WriteTarget writeTarget = new WriteTarget(environment, sourceType);
        final DtoTypology typology = metadata.naming().dtoTypology();

        if (typology.isSame()) {

            return;
        }
        final boolean patchApplierNeeded
            = metadata.operations().hasPatchById() || bulkConfig.operations().contains(BulkOperation.PATCH_FILTERED);

        if (patchApplierNeeded) {

            MergeDtoBuilderValidator.validate(typology, metadata.patch(), sourceType, environment);
        }
        UpdateByIdBuilderValidator.validate(dtoConfig, metadata.operations(), sourceType, environment);
        final ClassName dtoMapperType = typology.dtoMapperType();
        final ClassName entityMapperType = typology.entityMapperType();

        if (dtoMapperType == null || entityMapperType == null) {

            return;
        }
        final ClassName domainType = typology.domainTypeOr(metadata.entityTypeName());
        final List<PropertyDescriptor> propertiesWithId = DtoMembershipPlan.propertiesWithId(metadata);
        writeModelIfNeeded(environment, sourceType, domainType, propertiesWithId);
        final List<PropertyDescriptor> enriched
            = JavadocSchemaEnricher.enrich(propertiesWithId, sourceType, environment);
        final DtoMembership membership = VersionExposure.of(
            resolveMembership(enriched, dtoConfig, metadata.idBridge(), sourceType, environment), metadata, dtoConfig);
        final List<AnnotationSpec> recordAnnotations = recordAnnotations(sourceType, environment);
        final Map<String, RestrictedFieldConfig> restrictedFields
            = metadata.dtoContext().securityConfig().restrictedFields();
        final List<FlattenedGroup> groups = ValueObjectGrouping.bridgedBy(metadata, domainType);
        final List<MapperMethodSpec> dtoSpecs = writeWireArtefacts(writeTarget, metadata, typology,
            new RecordInputs(enriched, membership, recordAnnotations, restrictedFields), dtoConfig, domainType, groups);

        if (dtoConfig.effectiveEntityMapperClass().isEmpty()) {

            // Writing a relationship is always ignored — that is the related resource's own endpoint's
            // job. Reading one back out is ignored only where the store manages the association: it
            // is lazily loaded, and the mapper runs after the persistence session has closed. Where
            // the adapter fetched the related rows itself, ignoring them here would throw away what
            // it just read.
            writeTarget.write(
                new MapperInterfaceGenerator(entityMapperType.packageName(), entityMapperType.simpleName(), domainType,
                    List.of(MapperMethodSpec.withUpdate(metadata.entityTypeName(), TO_ENTITY_METHOD, TO_DOMAIN_METHOD,
                        PATCH_ENTITY_METHOD, ManagedEntityColumns.of(metadata, false),
                        ManagedEntityColumns.of(metadata, true))),
                    processorName).withIdBridge(idBridge(metadata))
                    .withFlattenedGroups(groups)
                    .publishingVersions(
                        new VersionPublishing(List.of(), VersionExposure.recordedFrom(metadata, dtoConfig),
                            NestedVersionedReferences.inEntity(metadata)))
                    .withReferences(referenceMapping(metadata))
                    .withAggregateReferences(MapperRelationshipPolicy.typedIdBridges(metadata))
                    .generate());
        }
        writeRestrictedFieldContributionIfNeeded(writeTarget, metadata, dtoSpecs);
    }

    /**
     * Writes the wire half — the request and response records and the mapper
     * between them — and answers the mapper specs the entity mapper needs.
     *
     * <p>
     * Nothing here is written for an entity reachable from nowhere. A record
     * carrying a password hash as a public component leaks it whether or not an
     * endpoint serves it: it prints through {@code toString()} and registers with
     * the JSON runtime. Suppressing the controller and keeping the records is what
     * removed the transport and left every artefact that could leak through it.
     * </p>
     *
     * @param  writeTarget where the sources are written.
     * @param  metadata    the entity the artefacts are written for.
     * @param  typology    the resolved per-layer naming.
     * @param  records     what the records are built from.
     * @param  dtoConfig   the resolved {@code @GenerateDto} configuration.
     * @param  domainType  the type the mappers map through.
     * @param  groups      the value-object groups the mappers flatten.
     * @return             the mapper specs, empty when the entity has no wire.
     */
    private List<MapperMethodSpec> writeWireArtefacts(
        final WriteTarget writeTarget, final EntityMetadata metadata, final DtoTypology typology,
        final RecordInputs records, final DtoConfig dtoConfig, final ClassName domainType,
        final List<FlattenedGroup> groups) {

        if (SourceAdapterPlanReader.isPersistOnly(writeTarget.origin())) {

            return List.of();
        }
        final List<MapperMethodSpec> dtoSpecs;

        if (dtoConfig.mode() == DtoConfig.Mode.SPLIT) {

            dtoSpecs = writeSplitArtefacts(writeTarget, typology, records.properties(), records.membership(),
                records.recordAnnotations(), dtoConfig, records.restrictedFields());
        } else {

            dtoSpecs = writeSingleArtefacts(writeTarget, typology, records.properties(), records.membership(),
                records.recordAnnotations(), dtoConfig, records.restrictedFields());
        }

        if (dtoConfig.effectiveDtoMapperClass().isEmpty()) {

            writeMapper(writeTarget, typology.dtoMapperType(), domainType, dtoSpecs, null, groups,
                new VersionPublishing(VersionExposure.exposedOn(records.membership(), typology, dtoConfig), null,
                    NestedVersionedReferences.inResponse(metadata, records.properties(), relatedResponseTypes)));
        }
        return dtoSpecs;
    }

    private void writeRestrictedFieldContributionIfNeeded(
        final WriteTarget writeTarget, final EntityMetadata metadata, final List<MapperMethodSpec> dtoSpecs) {

        final SecurityConfig security = metadata.dtoContext().securityConfig();

        if (!security.enabled() || security.restrictedFields().isEmpty()) {

            return;
        }
        final List<ClassName> dtoTypes = new ArrayList<>(dtoSpecs.size());

        for (final MapperMethodSpec spec: dtoSpecs) {

            if (spec.otherType() instanceof final ClassName dtoClassName) {

                dtoTypes.add(dtoClassName);
            }
        }
        writeTarget.write(RestrictedFieldContributionGenerator.generate(metadata.packageName(),
            metadata.entitySimpleName(), List.copyOf(dtoTypes), security.restrictedFields(), processorName));
    }

    /**
     * Returns how the entity mapper carries references: which to-ones it reads
     * back, through which related mappers, and which relationships its own
     * reference method leaves out.
     *
     * @param  metadata the entity metadata.
     * @return          the reference mapping.
     */
    private static ReferenceMapping referenceMapping(final EntityMetadata metadata) {

        final Set<ClassName> uses = new LinkedHashSet<>();
        final Set<String> mapped = new LinkedHashSet<>();
        final Set<String> relationships = new LinkedHashSet<>();

        for (final PropertyDescriptor property: metadata.properties()) {

            if (!property.isRelationship()) {

                continue;
            }
            relationships.add(property.fieldName());

            if (MapperRelationshipPolicy.readsThroughRelatedMapper(metadata, property)) {

                mapped.add(property.fieldName());
                uses.add(property.relationship().targetEntityMapperType());
            }
        }
        return new ReferenceMapping(metadata.entityTypeName(), List.copyOf(uses), mapped, relationships);
    }

    /**
     * Writes only the DTO record(s) — the {@code {Entity}Dto} (SINGLE) or the
     * {@code {Entity}Response}/{@code {Entity}Request}(/{@code PatchRequest})
     * (SPLIT) — without the domain model or the MapStruct mappers.
     *
     * <p>
     * This is the frontend-only emission: a standalone frontend deployable needs
     * the wire records its typed client and views bind to, but no domain model, no
     * Domain↔Dto mapper, and no Domain↔Entity mapper — those reference backend types
     * that a frontend-only app does not generate. No-op for NONE mode (the wire
     * shape is the entity itself, which a frontend-only app does not have).
     * </p>
     *
     * @param environment the environment the artefacts are written through
     * @param metadata    the entity metadata
     * @param dtoConfig   the resolved {@code @GenerateDto} config
     * @param sourceType  the user-annotated source type
     */
    void writeRecordsOnly(
        final SourceEnvironment environment, final EntityMetadata metadata, final DtoConfig dtoConfig,
        final SourceType sourceType) {

        final WriteTarget writeTarget = new WriteTarget(environment, sourceType);
        final DtoTypology typology = metadata.naming().dtoTypology();

        if (typology.isSame()) {

            return;
        }
        final List<PropertyDescriptor> propertiesWithId = DtoMembershipPlan.propertiesWithId(metadata);
        final List<PropertyDescriptor> enriched
            = JavadocSchemaEnricher.enrich(propertiesWithId, sourceType, environment);
        final DtoMembership membership = VersionExposure.of(
            resolveMembership(enriched, dtoConfig, metadata.idBridge(), sourceType, environment), metadata, dtoConfig);
        final List<AnnotationSpec> recordAnnotations = recordAnnotations(sourceType, environment);
        final Map<String, RestrictedFieldConfig> restrictedFields
            = metadata.dtoContext().securityConfig().restrictedFields();

        if (dtoConfig.mode() == DtoConfig.Mode.SPLIT) {

            writeSplitArtefacts(writeTarget, typology, enriched, membership, recordAnnotations, dtoConfig,
                restrictedFields);
        } else {

            writeSingleArtefacts(writeTarget, typology, enriched, membership, recordAnnotations, dtoConfig,
                restrictedFields);
        }
    }

    private List<MapperMethodSpec> writeSingleArtefacts(
        final WriteTarget writeTarget, final DtoTypology typology, final List<PropertyDescriptor> propertiesWithId,
        final DtoMembership membership, final List<AnnotationSpec> typeLevelAnnotations, final DtoConfig dtoConfig,
        final Map<String, RestrictedFieldConfig> restrictedFields) {

        final ClassName dtoType = typology.dtoTypeOr(typology.dtoMapperType());

        if (dtoConfig.dtoClass().isEmpty()) {

            writeRecord(writeTarget, dtoType, propertiesWithId, membership, DtoTarget.SINGLE, typeLevelAnnotations,
                restrictedFields);
        }
        return List.of(MapperMethodSpec.ofWithIgnoredReverse(dtoType, TO_DTO_METHOD, TO_DOMAIN_METHOD,
            MapperIgnores.forTarget(propertiesWithId, membership, DtoTarget.SINGLE)));
    }

    private List<MapperMethodSpec> writeSplitArtefacts(
        final WriteTarget writeTarget, final DtoTypology typology, final List<PropertyDescriptor> propertiesWithId,
        final DtoMembership membership, final List<AnnotationSpec> typeLevelAnnotations, final DtoConfig dtoConfig,
        final Map<String, RestrictedFieldConfig> restrictedFields) {

        final ClassName fallback = typology.dtoMapperType();
        final ClassName responseType = typology.responseTypeOr(fallback);
        final ClassName requestType = typology.requestTypeOr(fallback);

        if (dtoConfig.responseClass().isEmpty()) {

            writeRecord(writeTarget, responseType, propertiesWithId, membership, DtoTarget.RESPONSE,
                typeLevelAnnotations, restrictedFields);
        }

        if (dtoConfig.requestClass().isEmpty()) {

            writeRecord(writeTarget, requestType, propertiesWithId, membership, DtoTarget.REQUEST, typeLevelAnnotations,
                restrictedFields);
        }
        final List<MapperMethodSpec> specs = new ArrayList<>(3);
        // The response omits the same properties the request does — a collection relationship is
        // served as a sub-resource, not inlined — so its reverse method has to ignore them too.
        // Without this MapStruct fails the build on "Unmapped target property" for every collection.
        specs.add(MapperMethodSpec.ofWithIgnoredReverse(responseType, TO_RESPONSE_METHOD, TO_DOMAIN_METHOD,
            MapperIgnores.forReverseOf(propertiesWithId, membership, relatedResponseTypes)));
        specs.add(MapperMethodSpec.reverseOnly(requestType, TO_DOMAIN_METHOD,
            MapperIgnores.forTarget(propertiesWithId, membership, DtoTarget.REQUEST)));
        final ClassName patchRequestType = typology.patchRequestType();

        if (patchRequestType != null) {

            if (dtoConfig.patchClass().isEmpty()) {

                writeRecord(writeTarget, patchRequestType, propertiesWithId, membership, DtoTarget.PATCH_REQUEST,
                    typeLevelAnnotations, restrictedFields);
            }
            specs.add(MapperMethodSpec.reverseOnly(patchRequestType, TO_DOMAIN_METHOD,
                MapperIgnores.forTarget(propertiesWithId, membership, DtoTarget.PATCH_REQUEST)));
        }
        return List.copyOf(specs);
    }

    private static DtoMembership resolveMembership(
        final List<PropertyDescriptor> propertiesWithId, final DtoConfig dtoConfig,
        final @Nullable IdBridgeInfo idBridge, final SourceType sourceType, final SourceEnvironment environment) {

        return DtoMembershipPlan.resolve(propertiesWithId, dtoConfig, idBridge, sourceType, environment);
    }

    // The lifted user annotations and the framework's own @CompiledJson decision both land on every
    // generated record, so they are resolved together at each write entry point.
    private static
        List<AnnotationSpec> recordAnnotations(final SourceType sourceType, final SourceEnvironment environment) {

        final List<AnnotationSpec> lifted = RecordAnnotationLifter.lift(sourceType);
        final List<AnnotationSpec> compiledJson = CompiledJsonAnnotator.annotations(environment);

        if (compiledJson.isEmpty()) {

            return lifted;
        }
        final List<AnnotationSpec> combined = new ArrayList<>(lifted);
        combined.addAll(compiledJson);
        return List.copyOf(combined);
    }

    private void writeRecord(
        final WriteTarget writeTarget, final ClassName recordType, final List<PropertyDescriptor> propertiesWithId,
        final DtoMembership membership, final DtoTarget target, final List<AnnotationSpec> typeLevelAnnotations,
        final Map<String, RestrictedFieldConfig> restrictedFields) {

        final List<PropertyDescriptor> properties
            = shaped(VersionExposure.withVersion(propertiesWithId, membership, target), target, restrictedFields,
                relatedResponseTypes);
        writeTarget.write(new DtoRecordGenerator(recordType.packageName(), recordType.simpleName(), properties,
            membership, target, processorName, typeLevelAnnotations));
    }

    // A write-gated @RestrictedField becomes optional on a request record so its contract matches its
    // own authorization: an unprivileged caller cannot supply the field, so it cannot be required.
    private static List<PropertyDescriptor> shaped(
        final List<PropertyDescriptor> propertiesWithId, final DtoTarget target,
        final Map<String, RestrictedFieldConfig> restrictedFields, final RelatedResponseTypes relatedResponseTypes) {

        if (target != DtoTarget.REQUEST && target != DtoTarget.PATCH_REQUEST) {

            // A to-one component must publish the related entity's response record: its source record
            // never passes through this shaping, so reaching it through a relationship would bypass
            // the restriction and masking rules that entity's own response applies.
            return RelatedResponseComponents.retyped(propertiesWithId, relatedResponseTypes);
        }
        final List<PropertyDescriptor> relaxed = WriteGatedRequestFields.relax(propertiesWithId, restrictedFields);

        if (target == DtoTarget.PATCH_REQUEST) {

            return PatchShape.boxed(relaxed);
        }

        return relaxed;
    }

    /**
     * Emits the standalone {@code {Source}Model} domain class when the
     * SINGLE-mode source is a plain record that does not already
     * implement {@code Identifiable} — see
     * {@link DtoTypologyFactory#usesGeneratedModel(TypeElement)}. The
     * generated model carries the record's component set (id +
     * scalars) and is bound as the application-layer domain type, so
     * the user's record stays a spec-only annotation carrier.
     *
     * @param environment      the environment the model is written through.
     * @param sourceType       the user-annotated source type.
     * @param modelType        the generated model {@link ClassName}
     *                         (the domain type).
     * @param propertiesWithId the record's components, id first.
     */
    private void writeModelIfNeeded(
        final SourceEnvironment environment, final SourceType sourceType, final ClassName modelType,
        final List<PropertyDescriptor> propertiesWithId) {

        if (!DtoTypologyFactory.usesGeneratedModel(sourceType)) {

            return;
        }

        if (modelType.equals(sourceType.className())) {

            return;
        }
        environment.output()
            .write(new ModelImplGenerator(modelType.packageName(), modelType.simpleName(), sourceType.className(),
                SourceKind.RECORD, propertiesWithId, processorName).generate(), sourceType);
    }

    private void writeMapper(
        final WriteTarget writeTarget, final ClassName mapperType, final ClassName domainType,
        final List<MapperMethodSpec> specs, final MapperInterfaceGenerator.@Nullable IdBridge bridge,
        final List<FlattenedGroup> groups, final VersionPublishing versions) {

        writeTarget.write(new MapperInterfaceGenerator(mapperType.packageName(), mapperType.simpleName(), domainType,
            specs, processorName).withIdBridge(bridge)
            .withFlattenedGroups(groups)
            .publishingVersions(versions)
            .generate());
    }

    private static MapperInterfaceGenerator.@Nullable IdBridge idBridge(final EntityMetadata metadata) {

        final IdBridgeInfo info = metadata.idBridge();

        if (info == null) {

            return null;
        }
        final CodeBlock wrap;
        final CodeBlock unwrap;

        if (info.recordAccessor() == null) {

            wrap = CodeBlock.of("$N.$N()", MapperInterfaceGenerator.SOURCE_PARAM, info.embeddableAccessor());
            unwrap = CodeBlock.of("new $T($N)", info.embeddableType(), MapperInterfaceGenerator.SOURCE_PARAM);
        } else {

            wrap = CodeBlock.of(WRAP_FROM_ACCESSOR, info.userFacingType(), MapperInterfaceGenerator.SOURCE_PARAM,
                info.embeddableAccessor());
            unwrap = CodeBlock.of(WRAP_FROM_ACCESSOR, info.embeddableType(), MapperInterfaceGenerator.SOURCE_PARAM,
                info.recordAccessor());
        }
        return new MapperInterfaceGenerator.IdBridge(info.userFacingType(), info.embeddableType(), wrap, unwrap);
    }

    /**
     * Where a generated artefact is written and which declaration it is
     * attributed to.
     *
     * <p>
     * The two travel together through every write in this class, so grouping
     * them keeps the emission methods down to the arguments that actually vary
     * per artefact.
     * </p>
     *
     * @param environment the environment the artefact is written through
     * @param origin      the declaration the artefact was generated from
     */
    private record WriteTarget(SourceEnvironment environment, SourceType origin) {

        void write(final JavaFile file) {

            environment.output().write(file, origin);
        }

        void write(final DtoRecordGenerator generator) {

            generator.write(environment, origin);
        }
    }

    /**
     * What every wire record is built from, whatever the topology.
     *
     * <p>
     * Grouped because the SINGLE and SPLIT emitters take exactly this set and
     * differ only in how many records they write from it.
     * </p>
     *
     * @param  properties        the properties, carrying their schema Javadoc.
     * @param  membership        which property belongs to which DTO.
     * @param  recordAnnotations the type-level annotations lifted onto each record.
     * @param  restrictedFields  the per-field read and write role restrictions.
     * @author                   Malcolm Rozé
     * @since                    0.9.0
     */
    private record RecordInputs(
        List<PropertyDescriptor> properties, DtoMembership membership, List<AnnotationSpec> recordAnnotations,
        Map<String, RestrictedFieldConfig> restrictedFields) {}
}

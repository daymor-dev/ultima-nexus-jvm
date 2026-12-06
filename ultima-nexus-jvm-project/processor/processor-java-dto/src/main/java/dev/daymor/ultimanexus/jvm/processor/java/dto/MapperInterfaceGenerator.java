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

package dev.daymor.ultimanexus.jvm.processor.java.dto;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;

/**
 * Generates a MapStruct mapper interface that converts between a
 * primary type (the Domain) and one or more counterpart types,
 * driven by a list of {@link MapperMethodSpec} bindings.
 *
 * <p>
 * The generated interface is annotated with
 * {@code @Mapper(config = UltimaNexusMapperConfig.class)} so it
 * inherits the framework's mapper conventions (component model,
 * constructor injection, null-handling policy) from
 * {@link DtoClassNames#ULTIMA_NEXUS_MAPPER_CONFIG}. The interface
 * source carries zero Spring references — Spring projects flip
 * the generated {@code *Impl} to {@code @Component} via the
 * {@code -Amapstruct.defaultComponentModel=spring} processor
 * flag set by the framework's Gradle plugin, not by source-level
 * annotations on the mapper interface.
 * </p>
 *
 * <p>
 * For each spec in the list, the generator emits:
 * </p>
 * <ul>
 * <li>{@code <forwardName>(domain)} — Domain → counterpart, when
 * the spec's {@code forwardName} is non-empty. Skipped for
 * input-only counterparts (e.g. Request DTOs in SPLIT mode).</li>
 * <li>{@code <reverseName>(counterpart)} — counterpart → Domain.
 * Always emitted.</li>
 * </ul>
 *
 * <p>
 * SINGLE-mode callers pass a single spec
 * {@code MapperMethodSpec.of(dtoType, "toDto", "toDomain")}.
 * SPLIT-mode callers pass two or three specs (Response read,
 * Request write, optional PatchRequest patch).
 * </p>
 *
 * {@snippet :
 *
 * MapperInterfaceGenerator generator
 *     = new MapperInterfaceGenerator("com.example.dto", "CompanyDtoMapper", ClassName.get("com.example", "Company"),
 *         List.of(MapperMethodSpec.of(ClassName.get("com.example.dto", "CompanyResponse"), "toResponse", "toDomain"),
 *             MapperMethodSpec.of(ClassName.get("com.example.dto", "CompanyRequest"), "", "toDomain")),
 *         "com.example.processor.Proc");
 *
 * JavaFile javaFile = generator.generate();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class MapperInterfaceGenerator {

    /**
     * Method parameter name shared across all generated mapper methods,
     * including the strongly-typed id-bridge {@code default} methods —
     * an {@link IdBridge}'s conversion expressions reference this name.
     */
    public static final String SOURCE_PARAM = "source";

    /** Guard emitted at the head of every generated bridge method. */
    static final String NULL_GUARD = "if ($N == null)";

    /** The statement that guard returns. */
    static final String RETURN_NULL = "return null";

    /** The JavaPoet format of a class literal annotation member. */
    private static final String CLASS_LITERAL = "$T.class";

    /**
     * The literal {@code "target"} — doubles as the
     * {@code @MappingTarget} parameter name on in-place update methods
     * and the {@code @Mapping} annotation member naming the target
     * property.
     */
    private static final String TARGET_PARAM = "target";

    /**
     * The identity property name. An in-place {@code @MappingTarget}
     * merge always ignores it — the managed instance's identity must
     * never be reassigned.
     */
    private static final String ID_TARGET = "id";

    /** The package the generated mapper interface will live in. */
    private final String packageName;

    /** The simple name of the generated mapper interface. */
    private final String generatedSimpleName;

    /** The primary (Domain) type the mapper is centred on. */
    private final TypeName domainType;

    /** The per-counterpart mapping specifications. */
    private final List<MapperMethodSpec> specs;

    /** The fully qualified name of the processor that generated this mapper. */
    private final String processorClassName;

    /**
     * The optional strongly-typed id bridge — when set, the interface
     * gains two {@code default} conversion methods MapStruct auto-discovers
     * to map the wire-facing id type to and from the persistence
     * {@code @EmbeddedId} wrapper.
     */
    @Nullable
    private IdBridge idBridge;

    /**
     * Value-object groupings the domain type does not share, or empty when the
     * two ends of the mapper agree on the shape.
     */
    private List<FlattenedGroup> flattenedGroups = List.of();

    /** The to-one references the store holds as a typed id reference. */
    private List<AggregateReferenceBridge> aggregateReferences = List.of();

    /** What the mapper publishes of the row's version. */
    private VersionPublishing versionPublishing = VersionPublishing.NONE;

    /** How this entity mapper carries references to other entities, or {@code null} when it does not. */
    @Nullable
    private ReferenceMapping references;

    /**
     * Creates a new generator.
     *
     * @param packageName         the package the generated mapper
     *                            interface will live in
     * @param generatedSimpleName the simple name of the generated
     *                            mapper interface
     * @param domainType          the primary type the mapper is
     *                            centred on (the Domain)
     * @param specs               the per-counterpart mapping
     *                            specifications; defensively
     *                            copied
     * @param processorClassName  the fully qualified name of the
     *                            processor that produced this
     *                            interface, embedded in
     *                            {@code @Generated}
     */
    public MapperInterfaceGenerator(
        final String packageName, final String generatedSimpleName, final TypeName domainType,
        final List<MapperMethodSpec> specs, final String processorClassName) {

        this.packageName = packageName;
        this.generatedSimpleName = generatedSimpleName;
        this.domainType = domainType;
        this.specs = List.copyOf(specs);
        this.processorClassName = processorClassName;
    }

    /**
     * Registers a strongly-typed id bridge so the generated interface
     * emits two {@code default} conversion methods between the wire-facing
     * id type and the persistence {@code @EmbeddedId} wrapper. MapStruct
     * auto-discovers same-interface default methods for the {@code id}
     * field conversion, so no explicit {@code @Mapping} is needed.
     *
     * @param  bridge the id bridge, or {@code null} to clear it
     * @return        this generator for chaining
     */
    public MapperInterfaceGenerator withIdBridge(@Nullable final IdBridge bridge) {

        this.idBridge = bridge;
        return this;
    }

    /**
     * Registers the value-object groupings the domain type does not share.
     *
     * <p>
     * Needed only when the domain on one end of the mapper is the user's own
     * flat type while the generated type on the other end carries the grouping.
     * Each group contributes one {@code @Mapping} per member, in whichever
     * direction flattens, so MapStruct sees a source for every target it must
     * fill rather than an unmapped member on both sides at once.
     * </p>
     *
     * @param  groups the groupings; empty when the two ends agree
     * @return        this generator for chaining
     */
    public MapperInterfaceGenerator withFlattenedGroups(final List<FlattenedGroup> groups) {

        this.flattenedGroups = List.copyOf(groups);
        return this;
    }

    /**
     * Registers the to-one references the store holds as a typed id reference.
     *
     * <p>
     * Each contributes two {@code default} conversion methods, between the related model and the reference, which
     * MapStruct discovers by their types.
     * </p>
     *
     * @param  bridges the references; empty when the store holds none that way
     * @return         this generator for chaining
     */
    public MapperInterfaceGenerator withAggregateReferences(final List<AggregateReferenceBridge> bridges) {

        this.aggregateReferences = List.copyOf(new LinkedHashSet<>(bridges));
        return this;
    }

    /**
     * Publishes the row's version: the forward mapping to the given response types fills their {@code version} from the
     * version ledger, and an entity mapper records the entity's version against every domain instance it builds.
     *
     * @param  publishing what to publish
     * @return            this generator for chaining
     */
    public MapperInterfaceGenerator publishingVersions(final VersionPublishing publishing) {

        this.versionPublishing = publishing;
        return this;
    }

    /**
     * Registers how this entity mapper carries references to other entities.
     *
     * <p>
     * A to-one reference is read back through the related entity mapper's
     * {@code toReference} — the related row as a model with its own references
     * left out, so reading a row never walks a chain of rows beyond the one it
     * names. This mapper offers the same method for the entities that
     * reference it.
     * </p>
     *
     * @param  mapping the entity type, its references, and the mappers they
     *                 are read through
     * @return         this generator for chaining
     */
    public MapperInterfaceGenerator withReferences(final ReferenceMapping mapping) {

        this.references = mapping;
        return this;
    }

    /**
     * Generates the {@link JavaFile} for the mapper interface.
     *
     * @return the generated {@link JavaFile}
     */
    public JavaFile generate() {

        final TypeSpec.Builder typeBuilder = TypeSpec.interfaceBuilder(generatedSimpleName)
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(AnnotationSpec.builder(ProcessorClassNames.GENERATED)
                .addMember("value", "$S", processorClassName)
                .build())
            .addAnnotation(mapperAnnotation());

        for (final MapperMethodSpec spec: specs) {

            if (!spec.forwardName().isEmpty()) {

                typeBuilder.addMethod(versionPublishing.expose(toMethod(spec.forwardName(), domainType,
                    spec.otherType(), spec.ignoredUpdateTargets(), false, true), spec.otherType()));
            }
            final MethodSpec reverse = toMethod(spec.reverseName(), spec.otherType(), domainType,
                spec.ignoredReverseTargets(), spec.disableReverseBuilder(), false);

            if (references == null) {

                typeBuilder.addMethod(reverse);
            } else {

                typeBuilder.addMethod(references.qualify(reverse, spec.otherType()));
            }

            if (spec.updateName() != null) {

                typeBuilder.addMethod(updateMethod(spec.updateName(), spec.otherType(), spec.ignoredUpdateTargets()));
            }
        }

        versionPublishing.nestedReferences().forEach(typeBuilder::addMethod);
        versionPublishing.recorder(domainType).ifPresent(typeBuilder::addMethod);
        groups().factories().forEach(typeBuilder::addMethod);

        // Built as the entity-to-domain read is, so any value-object grouping between the two ends is
        // crossed the same way; only its references are left out.
        if (references != null) {

            typeBuilder.addMethod(references.name(toMethod(ReferenceMapping.METHOD, references.entityType(), domainType,
                references.relationshipFields(), false, false)));
        }

        for (final AggregateReferenceBridge bridge: aggregateReferences) {

            typeBuilder.addMethod(bridge.referenceFromModel());
            typeBuilder.addMethod(bridge.modelFromReference());
        }

        if (idBridge != null) {

            // unwrap: wire-facing source -> embeddable; wrap: embeddable source -> wire-facing.
            typeBuilder
                .addMethod(bridgeMethod(idBridge.embeddableType(), idBridge.userFacingType(), idBridge.unwrap()));
            typeBuilder.addMethod(bridgeMethod(idBridge.userFacingType(), idBridge.embeddableType(), idBridge.wrap()));
        }

        return JavaFile.builder(packageName, typeBuilder.build()).skipJavaLangImports(true).build();
    }

    private FlattenedGroupMappings groups() {

        return new FlattenedGroupMappings(flattenedGroups, domainType);
    }

    // The references a mapper reads through other entity mappers name those mappers in uses.
    private AnnotationSpec mapperAnnotation() {

        final AnnotationSpec.Builder mapper = AnnotationSpec.builder(DtoClassNames.MAPPER)
            .addMember("config", CLASS_LITERAL, DtoClassNames.ULTIMA_NEXUS_MAPPER_CONFIG);

        if (references != null) {

            // An entity referencing its own type reads the reference through its own methods: MapStruct refuses
            // a mapper naming itself in uses.
            final ClassName self = ClassName.get(packageName, generatedSimpleName);

            references.uses()
                .stream()
                .filter(used -> !self.equals(used))
                .forEach(used -> mapper.addMember("uses", CLASS_LITERAL, used));
        }
        return mapper.build();
    }

    private static MethodSpec bridgeMethod(final TypeName returnType, final TypeName paramType, final CodeBlock body) {

        return MethodSpec.methodBuilder("map")
            .addModifiers(Modifier.PUBLIC, Modifier.DEFAULT)
            .returns(returnType)
            .addParameter(paramType, SOURCE_PARAM)
            .beginControlFlow(NULL_GUARD, SOURCE_PARAM)
            .addStatement(RETURN_NULL)
            .endControlFlow()
            .addStatement("return $L", body)
            .build();
    }

    /**
     * Returns the {@link ClassName} of the generated mapper
     * interface.
     *
     * @return the fully qualified {@link ClassName}
     */
    public ClassName generatedClassName() {

        return ClassName.get(packageName, generatedSimpleName);
    }

    private static AnnotationSpec ignoreMapping(final String target) {

        return AnnotationSpec.builder(DtoClassNames.MAPPING)
            .addMember(TARGET_PARAM, "$S", target)
            .addMember("ignore", "$L", true)
            .build();
    }

    private MethodSpec toMethod(
        final String methodName, final TypeName inputType, final TypeName returnType, final Set<String> ignoredTargets,
        final boolean disableBuilder, final boolean targetIsGrouped) {

        final MethodSpec.Builder method = MethodSpec.methodBuilder(methodName)
            .addModifiers(Modifier.PUBLIC, Modifier.ABSTRACT)
            .returns(returnType)
            .addParameter(inputType, SOURCE_PARAM);

        if (disableBuilder) {

            method.addAnnotation(disableBuilderForUpdate());
        }
        groups().addMappings(method, targetIsGrouped);

        for (final String target: sortedTargets(ignoredTargets)) {

            method.addAnnotation(ignoreMapping(target));
        }
        return method.build();
    }

    private
        MethodSpec updateMethod(final String methodName, final TypeName targetType, final Set<String> ignoredTargets) {

        final MethodSpec.Builder method = MethodSpec.methodBuilder(methodName)
            .addModifiers(Modifier.PUBLIC, Modifier.ABSTRACT)
            .returns(void.class)
            .addAnnotation(disableBuilderForUpdate())
            .addParameter(domainType, SOURCE_PARAM)
            .addParameter(
                ParameterSpec.builder(targetType, TARGET_PARAM).addAnnotation(DtoClassNames.MAPPING_TARGET).build());

        groups().addReplacements(method);
        final Set<String> merged = new LinkedHashSet<>(ignoredTargets);
        merged.add(ID_TARGET);

        for (final String target: sortedTargets(merged)) {

            method.addAnnotation(ignoreMapping(target));
        }
        return method.build();
    }

    private static AnnotationSpec disableBuilderForUpdate() {

        final AnnotationSpec noBuilder
            = AnnotationSpec.builder(DtoClassNames.MAPSTRUCT_BUILDER).addMember("disableBuilder", "$L", true).build();
        return AnnotationSpec.builder(DtoClassNames.BEAN_MAPPING).addMember("builder", "$L", noBuilder).build();
    }

    private static List<String> sortedTargets(final Set<String> ignoredTargets) {

        final List<String> sorted = new ArrayList<>(ignoredTargets);
        sorted.sort(Comparator.naturalOrder());
        return sorted;
    }

    /**
     * A strongly-typed id bridge: the wire-facing id type, the
     * persistence {@code @EmbeddedId} wrapper type, and the two
     * conversion-expression bodies MapStruct discovers as
     * {@code default} methods.
     *
     * <p>
     * {@code wrap} converts an in-scope {@code source} of the embeddable
     * type to the wire-facing type; {@code unwrap} converts a
     * wire-facing {@code source} to the embeddable. Both are rendered
     * after a {@code null} guard, so they may assume {@code source} is
     * non-null.
     * </p>
     *
     * @param  userFacingType the wire-facing id type (e.g. {@code UUID})
     * @param  embeddableType the persistence {@code @EmbeddedId} wrapper
     * @param  wrap           embeddable {@code source} → wire-facing
     * @param  unwrap         wire-facing {@code source} → embeddable
     * @author                Malcolm Rozé
     * @since                 0.9.0
     */
    public record IdBridge(TypeName userFacingType, TypeName embeddableType, CodeBlock wrap, CodeBlock unwrap) {}
}

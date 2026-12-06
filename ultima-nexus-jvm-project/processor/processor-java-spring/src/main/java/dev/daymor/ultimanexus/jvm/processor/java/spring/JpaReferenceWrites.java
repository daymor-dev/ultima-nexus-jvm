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
import java.util.Set;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import com.squareup.javapoet.TypeVariableName;

import dev.daymor.ultimanexus.jvm.processor.common.DomainReferences;
import dev.daymor.ultimanexus.jvm.processor.common.DomainShape;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.element.GetterNames;

/**
 * Emits how a generated JPA persistence adapter writes the to-one references
 * a row carries.
 *
 * <p>
 * A write names a related row by its id only: the request carries
 * {@code {"company": {"id": …}}}, a sub-resource path carries the parent's id,
 * and the domain model holds an id-only related model. None of these is a
 * managed entity, and handing one to the persistence context is refused — an
 * id-only copy of a versioned row has no version, so Hibernate cannot tell it
 * from a new row — or, through a cascade, writes the copy's blanks back over the
 * related row. The adapter therefore resolves every such reference, inside the
 * write's transaction, to the managed row with {@code EntityManager.find}: one
 * primary-key read, usually served by the persistence context, that also yields
 * the loaded row the response is built from once the transaction has ended.
 * A reference to a row that does not exist answers {@code NotFoundException}
 * (404) before anything is written, instead of a foreign-key violation at
 * flush.
 * </p>
 *
 * <p>
 * Two adapter shapes use it. One whose domain model is a separate class sets
 * each reference on the mapped entity from the model
 * ({@link #helper(ClassName, ClassName)}); one whose entity is its own model
 * rebuilds the entity with the resolved references
 * ({@link #entityHelper(TypeName)}). A reference that cascades a persist or
 * a merge is left as sent there: it carries the related row's state on
 * purpose.
 * </p>
 *
 * {@snippet :
 *
 * JpaReferenceWrites references = new JpaReferenceWrites(metadata);
 *
 * if (references.applies()) {
 *
 *     adapter.addMethod(references.resolver("entityManager"));
 *     adapter.addMethod(references.helper(entityType, domainType));
 * }
 * // repo.save(withReferences(mapper.toEntity(model), model))
 * }
 *
 * @author Malcolm Rozé
 * @see    DomainReferences
 * @since  0.9.0
 */
public final class JpaReferenceWrites {

    /** The generated helper's name. */
    public static final String HELPER_NAME = "withReferences";

    /** The generated resolver's name. */
    public static final String RESOLVER_NAME = "reference";

    /** The helper's entity parameter. */
    private static final String ENTITY = "entity";

    /** The adapter's entity-manager field, which the generated adapter injects under this name. */
    private static final String ENTITY_MANAGER = "entityManager";

    /** The helper's model parameter. */
    private static final String MODEL = "model";

    /** The resolver's type parameter. */
    private static final String TYPE = "type";

    /** The resolver's id parameter. */
    private static final String ID = "id";

    /** The resolver's parameter naming the related resource in the not-found answer. */
    private static final String NAME = "name";

    /** The resolver's resolved-row local. */
    private static final String FOUND = "found";

    /** The cascade types under which a reference carries the related row's state. */
    private static final Set<String> STATE_CASCADES = Set.of("ALL", "PERSIST", "MERGE");

    /** The statement returning a named local. */
    private static final String RETURN_NAMED = "return $N";

    /** The resolved reference: {@code reference(Target.class, <id>, "Target")}. */
    private static final String REFERENCE_CALL = RESOLVER_NAME + "($T.class, $N.$N().getId(), $S)";

    /** The generated resolver's name for a reference to an owned entity. */
    private static final String OWNED_RESOLVER_NAME = "readableReference";

    /** Refuses a row as a missing one. */
    private static final String THROW_NOT_FOUND = "throw new $T($N, $N)";

    /** The resolver's parameter saying whether the caller reads the named row. */
    private static final String READABLE = "readable";

    /**
     * The resolved reference to an owned entity, which the caller must read:
     * {@code readableReference(Target.class, <id>, "Target", targetOwnership.readableReference(em, ...))}.
     */
    private static final String READABLE_CALL = OWNED_RESOLVER_NAME
        + "($T.class, $N.$N().getId(), $S, $N.readableReference($N, $T.class, $N.$N().getId(), $S, $S))";

    /** The entity whose adapter is generated. */
    private final EntityMetadata metadata;

    /** The references the adapter writes. */
    private final List<PropertyDescriptor> references;

    /** The references among them that point at an owned entity the caller must read. */
    private final OwnedReferenceTargets ownedTargets;

    /**
     * Creates the emitter for the adapter of an entity whose domain model is
     * a separate class.
     *
     * @param entityMetadata the entity.
     */
    public JpaReferenceWrites(final EntityMetadata entityMetadata) {

        this(entityMetadata,
            entityMetadata.properties()
                .stream()
                .filter(property -> DomainReferences.mappedByReference(entityMetadata, property))
                .toList(),
            OwnedReferenceTargets.of(entityMetadata));
    }

    private JpaReferenceWrites(
        final EntityMetadata entityMetadata, final List<PropertyDescriptor> writtenReferences,
        final OwnedReferenceTargets targets) {

        this.metadata = entityMetadata;
        this.references = writtenReferences;
        this.ownedTargets = targets;
    }

    /**
     * Creates the emitter for the adapter of an entity that is its own model.
     *
     * @param  entityMetadata the entity.
     * @return                the emitter, resolving every owning to-one
     *                        reference that cascades no state.
     */
    public static JpaReferenceWrites forEntityModel(final EntityMetadata entityMetadata) {

        return new JpaReferenceWrites(entityMetadata,
            entityMetadata.properties().stream().filter(JpaReferenceWrites::resolvedOnEntity).toList(),
            OwnedReferenceTargets.none());
    }

    /**
     * Returns whether the adapter writes any reference.
     *
     * @return whether a helper is generated.
     */
    public boolean applies() {

        return !references.isEmpty();
    }

    /**
     * Returns the resolver turning a related row's id into the managed row.
     *
     * @param  entityManager the adapter's entity-manager field.
     * @return               the resolver, {@code <T> T reference(Class<T>, Object, String)}.
     */
    public MethodSpec resolver(final String entityManager) {

        final TypeVariableName row = TypeVariableName.get("T");
        return MethodSpec.methodBuilder(RESOLVER_NAME)
            .addModifiers(Modifier.PRIVATE)
            .addTypeVariable(row)
            .returns(row)
            .addParameter(ParameterSpec.builder(ParameterizedTypeName.get(ClassName.get(Class.class), row), TYPE)
                .addModifiers(Modifier.FINAL)
                .build())
            .addParameter(ParameterSpec.builder(Object.class, ID).addModifiers(Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(String.class, NAME).addModifiers(Modifier.FINAL).build())
            .addStatement("final $T $N = $N.find($N, $N)", row, FOUND, entityManager, TYPE, ID)
            .beginControlFlow("if ($N == null)", FOUND)
            .addStatement(THROW_NOT_FOUND, OwnedRowClassNames.NOT_FOUND_EXCEPTION, NAME, ID)
            .endControlFlow()
            .addStatement(RETURN_NAMED, FOUND)
            .build();
    }

    /**
     * Returns whether any written reference points at an owned entity, whose
     * rows the caller must be able to read.
     *
     * @return whether {@link #ownedResolver()} and {@link #injectTargets} apply.
     */
    public boolean checksReadScope() {

        return !checkedReferences().isEmpty();
    }

    /**
     * Declares the ownership beans of the owned entities the adapter references.
     *
     * @param adapter     the adapter type being built.
     * @param constructor its constructor, which receives the beans.
     * @param assignment  the constructor's field-assignment template.
     */
    public void injectTargets(
        final TypeSpec.Builder adapter, final MethodSpec.Builder constructor, final String assignment) {

        ownedTargets.inject(adapter, constructor, assignment);
    }

    /**
     * Returns the resolver for a reference to an owned entity: it answers
     * {@code NotFoundException} (404) for a row the caller may not read, exactly as
     * for one that does not exist, before resolving it like {@link #resolver}.
     *
     * @return the resolver, {@code <T> T readableReference(Class<T>, Object, String, boolean)}.
     */
    public MethodSpec ownedResolver() {

        final TypeVariableName row = TypeVariableName.get("T");
        return MethodSpec.methodBuilder(OWNED_RESOLVER_NAME)
            .addModifiers(Modifier.PRIVATE)
            .addTypeVariable(row)
            .returns(row)
            .addParameter(ParameterSpec.builder(ParameterizedTypeName.get(ClassName.get(Class.class), row), TYPE)
                .addModifiers(Modifier.FINAL)
                .build())
            .addParameter(ParameterSpec.builder(Object.class, ID).addModifiers(Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(String.class, NAME).addModifiers(Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(boolean.class, READABLE).addModifiers(Modifier.FINAL).build())
            .beginControlFlow("if (!$N)", READABLE)
            .addStatement(THROW_NOT_FOUND, OwnedRowClassNames.NOT_FOUND_EXCEPTION, NAME, ID)
            .endControlFlow()
            .addStatement("return $N($N, $N, $N)", RESOLVER_NAME, TYPE, ID, NAME)
            .build();
    }

    /**
     * Returns the helper setting every reference on an entity from a separate
     * domain model.
     *
     * @param  entityType the stored entity.
     * @param  domainType the domain model.
     * @return            the helper.
     */
    public MethodSpec helper(final ClassName entityType, final ClassName domainType) {

        final MethodSpec.Builder helper = MethodSpec.methodBuilder(HELPER_NAME)
            .addModifiers(Modifier.PRIVATE)
            .returns(entityType)
            .addParameter(ParameterSpec.builder(entityType, ENTITY).addModifiers(Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(domainType, MODEL).addModifiers(Modifier.FINAL).build());

        for (final PropertyDescriptor reference: references) {

            final String accessor = GetterNames.toAccessorName(reference.fieldName(),
                DomainReferences.domainFieldType(metadata, reference), DomainShape.of(metadata));
            helper.addStatement("$N.$N($N.$N() == null ? null : $L)", ENTITY,
                GetterNames.toSetterName(reference.fieldName()), MODEL, accessor, resolved(reference, accessor));
        }
        return helper.addStatement(RETURN_NAMED, ENTITY).build();
    }

    /**
     * Returns the helper rebuilding an entity that is its own model with every
     * reference resolved.
     *
     * @param  entityType the stored entity, built through its
     *                    {@code toBuilder()}.
     * @return            the helper.
     */
    public MethodSpec entityHelper(final TypeName entityType) {

        final CodeBlock.Builder rebuilt = CodeBlock.builder().add("return $N.toBuilder()", ENTITY).indent();

        for (final PropertyDescriptor reference: references) {

            final String getter = GetterNames.toGetterName(reference.fieldName(), reference.type());
            rebuilt.add("\n.$N($N.$N() == null ? null : " + REFERENCE_CALL + ")", reference.fieldName(), ENTITY, getter,
                reference.relationship().targetEntityType(), ENTITY, getter,
                OwnedReferenceTargets.sourceNameOf(reference));
        }
        return MethodSpec.methodBuilder(HELPER_NAME)
            .addModifiers(Modifier.PRIVATE)
            .returns(entityType)
            .addParameter(ParameterSpec.builder(entityType, ENTITY).addModifiers(Modifier.FINAL).build())
            .addStatement(rebuilt.add("\n.build()").unindent().build())
            .build();
    }

    /**
     * Wraps an expression producing an entity so the references are set on it
     * from the model it was mapped from.
     *
     * @param  entity the entity expression.
     * @param  model  the model it was mapped from.
     * @return        the wrapped expression, or the expression itself when
     *                no reference is written.
     */
    public CodeBlock wrap(final CodeBlock entity, final CodeBlock model) {

        if (!applies()) {

            return entity;
        }
        return CodeBlock.of("$N($L, $L)", HELPER_NAME, entity, model);
    }

    /**
     * Wraps an expression producing an entity that is its own model so its
     * references are resolved.
     *
     * @param  entity the entity expression.
     * @return        the wrapped expression, or the expression itself when
     *                no reference is written.
     */
    public CodeBlock wrap(final CodeBlock entity) {

        if (!applies()) {

            return entity;
        }
        return CodeBlock.of("$N($L)", HELPER_NAME, entity);
    }

    /**
     * Sets the references on an entity already managed, in place: a patch
     * writes into the managed row, so its references are set on it after the
     * mapper has written everything else.
     *
     * {@snippet :
     *
     * method.addCode(references.onto("managed", "model"));
     * }
     *
     * @param  managed the local holding the managed entity.
     * @param  model   the parameter holding the model it is written from.
     * @return         the statement, or nothing when no reference is written.
     */
    public CodeBlock onto(final String managed, final String model) {

        if (!applies()) {

            return CodeBlock.of("");
        }
        return CodeBlock.builder().addStatement("$N($N, $N)", HELPER_NAME, managed, model).build();
    }

    /**
     * Returns a list of entities that are their own model with each one's
     * references resolved.
     *
     * @param  items the list parameter.
     * @return       the mapped list, or the parameter itself when no
     *               reference is written.
     */
    public CodeBlock wrapEach(final String items) {

        if (!applies()) {

            return CodeBlock.of("$N", items);
        }
        return CodeBlock.of("$N.stream().map(this::$N).toList()", items, HELPER_NAME);
    }

    private CodeBlock resolved(final PropertyDescriptor reference, final String accessor) {

        final ClassName target = reference.relationship().targetEntityType();

        if (!checkedReferences().contains(reference)) {

            return CodeBlock.of(REFERENCE_CALL, target, MODEL, accessor, OwnedReferenceTargets.sourceNameOf(reference));
        }
        return CodeBlock.of(READABLE_CALL, target, MODEL, accessor, OwnedReferenceTargets.sourceNameOf(reference),
            OwnedReferenceTargets.fieldOf(reference), ENTITY_MANAGER, target, MODEL, accessor,
            metadata.entityTypeName().canonicalName(), reference.fieldName());
    }

    private List<PropertyDescriptor> checkedReferences() {

        return references.stream().filter(ownedTargets.references()::contains).toList();
    }

    private static boolean resolvedOnEntity(final PropertyDescriptor property) {

        return property.isRelationship()
            && property.relationship().isToOne()
            && property.relationship().mappedBy().isEmpty()
            && property.relationship().cascade().stream().noneMatch(STATE_CASCADES::contains);
    }
}

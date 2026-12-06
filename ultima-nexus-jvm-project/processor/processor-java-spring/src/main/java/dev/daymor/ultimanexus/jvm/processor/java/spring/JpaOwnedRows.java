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

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;

/**
 * Addresses an owned entity's rows by id only within the caller's scope, in the
 * generated JPA repository and persistence adapter.
 *
 * <p>
 * Spring Data's own {@code findById}, {@code existsById} and {@code deleteById}
 * take no predicate, so an owned row reached through them is anybody's: a lookup
 * would disclose another subject's row and a delete would remove it. An owned
 * entity's rows are therefore addressed through a specification the generated
 * {@code {Entity}OwnershipSpec} bean builds — the read scope for a lookup, the
 * writable scope for a change — and a row outside it is reported exactly as an
 * absent id is. For an unowned entity every method here renders the plain Spring
 * Data call, so a generator can use it unconditionally.
 * </p>
 *
 * {@snippet :
 *
 * JpaOwnedRows rows = new JpaOwnedRows(metadata);
 * method.addStatement("return $L.map($N::toDomain)", rows.readable("noteRepository", CodeBlock.of("id")), "mapper");
 * }
 *
 * @author Malcolm Rozé
 * @see    OwnedRowClassNames
 * @since  0.9.0
 */
final class JpaOwnedRows {

    /** The injected ownership bean's field. */
    static final String FIELD = "ownership";

    /**
     * The generated ownership bean's suffix, spelled out rather than shared with the
     * stack module that emits the bean, which depends on this one.
     */
    private static final String SPEC_SUFFIX = "OwnershipSpec";

    /** A plain Spring Data lookup by id. */
    private static final String FIND_BY_ID = "$N.findById($L)";

    /** The entity whose rows are addressed. */
    private final EntityMetadata metadata;

    /**
     * Creates the owned-row emission for one entity.
     *
     * @param entity the entity metadata.
     */
    JpaOwnedRows(final EntityMetadata entity) {

        this.metadata = entity;
    }

    /**
     * Declares the injected ownership bean on the adapter of an owned entity.
     *
     * @param adapter     the adapter type being built.
     * @param constructor its constructor, which receives the bean.
     * @param assignment  the constructor's field-assignment template.
     */
    void inject(final TypeSpec.Builder adapter, final MethodSpec.Builder constructor, final String assignment) {

        if (!metadata.owned()) {

            return;
        }
        adapter.addField(FieldSpec.builder(type(), FIELD, Modifier.PRIVATE, Modifier.FINAL).build());
        constructor.addParameter(ParameterSpec.builder(type(), FIELD).addModifiers(Modifier.FINAL).build())
            .addStatement(assignment, FIELD, FIELD);
    }

    /**
     * Returns whether the entity inherits its ownership from a parent, so that a write asks the parent rather
     * than an owner column.
     *
     * @return whether the entity is owned through a parent.
     */
    boolean asksParent() {

        return metadata.owned() && metadata.ownership().derived();
    }

    /**
     * Declares the adapter's answer to whether the caller may write a parent row.
     *
     * @param adapter       the adapter type being built.
     * @param entityManager the adapter's entity-manager field.
     */
    void addParentWritable(final TypeSpec.Builder adapter, final String entityManager) {

        if (!asksParent()) {

            return;
        }
        final ClassName parentEntity = metadata.ownerParentReference()
            .map(reference -> reference.relationship().targetEntityType())
            .orElseThrow();

        adapter.addMethod(MethodSpec.methodBuilder("parentWritable")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(boolean.class)
            .addParameter(ParameterSpec.builder(Object.class, "parentId").addModifiers(Modifier.FINAL).build())
            .addStatement("return $N.writableParent($N, $T.class, parentId)", FIELD, entityManager, parentEntity)
            .build());
    }

    /**
     * Returns whether the adapter needs the entity manager to lock an owned row before changing or removing it.
     *
     * @param  ops the entity's operations.
     * @return     whether an owned row is written or deleted by id.
     */
    boolean locksThroughEntityManager(final CrudOperationSet ops) {

        return metadata.owned() && (ops.hasDeleteById() || ops.hasUpdateById() || ops.hasSave());
    }

    /**
     * Writes the owner the service decided onto a managed row, after the mapper's patch.
     *
     * <p>
     * The mapper's patch skips every {@code null} value, so on its own it can never
     * clear the owner — and a cleared owner is exactly what a shared-role holder
     * asks for when they share their row with everybody. The service has already
     * decided the owner the row may carry, {@code null} included, so the adapter
     * writes that decision as it is rather than leaving the stored owner in place.
     * An owner that is a relationship is written by the reference writes instead.
     * </p>
     *
     * {@snippet :
     *
     * method.addCode(rows.ownerOnto("managed", "model"));
     * // managed.setOwner(model.getOwner());
     * }
     *
     * @param  managed the managed entity variable.
     * @param  model   the domain-model variable carrying the decided owner.
     * @return         the write, empty for an entity with no scalar owner.
     */
    CodeBlock ownerOnto(final String managed, final String model) {

        if (!writesScalarOwner()) {

            return CodeBlock.of("");
        }
        final String owner = metadata.ownership().ownerProperty();

        return CodeBlock.builder()
            .addStatement("$N.$N($L)", managed, "set" + Character.toUpperCase(owner.charAt(0)) + owner.substring(1),
                ServiceOwnedWritesWeave.ownerRead(metadata, model))
            .build();
    }

    private boolean writesScalarOwner() {

        return metadata.owned()
            && !metadata.ownership().derived()
            && !metadata.ownerIsRelationship()
            && !metadata.ownership().reachesThroughRelationship();
    }

    /**
     * Returns the lookup of a row the caller may read.
     *
     * @param  repository the repository field.
     * @param  id         the repository-facing id expression.
     * @return            an {@code Optional} of the row.
     */
    CodeBlock readable(final String repository, final CodeBlock id) {

        if (!metadata.owned()) {

            return CodeBlock.of(FIND_BY_ID, repository, id);
        }
        return CodeBlock.of("$N.findOne($N.readableRow($L))", repository, FIELD, id);
    }

    /**
     * Returns the lookup of a row the caller may change.
     *
     * @param  repository the repository field.
     * @param  id         the repository-facing id expression.
     * @return            an {@code Optional} of the row.
     */
    CodeBlock writable(final String repository, final CodeBlock id) {

        if (!metadata.owned()) {

            return CodeBlock.of(FIND_BY_ID, repository, id);
        }
        return CodeBlock.of("$N.findOne($N.writableRow($L))", repository, FIELD, id);
    }

    /**
     * Returns the read a change or removal by id starts from: the row locked within the writable scope for an
     * owned entity, so the write that follows changes a row the scope still covers; the plain lookup by id
     * otherwise.
     *
     * @param  repository    the repository field.
     * @param  entityManager the entity manager field.
     * @param  id            the repository-typed id expression.
     * @return               an {@code Optional} of the managed entity.
     */
    CodeBlock locked(final String repository, final String entityManager, final CodeBlock id) {

        if (!metadata.owned()) {

            return CodeBlock.of(FIND_BY_ID, repository, id);
        }
        return CodeBlock.of("$T.lock($N, $T.class, $N.writableRow($L))", SpringClassNames.JPA_CONDITIONAL_WRITER,
            entityManager, metadata.entityTypeName(), FIELD, id);
    }

    /**
     * Returns what a compare-and-set write addresses its row by: the id
     * itself for an unowned entity, the row within the caller's writable scope
     * for an owned one.
     *
     * <p>
     * Passed to {@code JpaConditionalWriter}, whose overloads take either, the
     * scope joins the write's locking read, so a row the caller may not change
     * is one that does not match — decided in the same statement as the
     * caller's condition, not checked beforehand.
     * </p>
     *
     * @param  id the repository-facing id expression.
     * @return    the id, or the specification addressing the writable row.
     */
    CodeBlock conditionalRow(final CodeBlock id) {

        if (!metadata.owned()) {

            return id;
        }
        return CodeBlock.of("$N.writableRow($L)", FIELD, id);
    }

    /**
     * Returns whether a row the caller may read exists.
     *
     * @param  repository the repository field.
     * @param  id         the repository-facing id expression.
     * @return            the boolean expression.
     */
    CodeBlock exists(final String repository, final CodeBlock id) {

        if (!metadata.owned()) {

            return CodeBlock.of("$N.existsById($L)", repository, id);
        }
        return CodeBlock.of("$N.exists($N.readableRow($L))", repository, FIELD, id);
    }

    /**
     * Returns the statement deleting a row by id.
     *
     * <p>
     * An owned row is removed through the entity manager once found writable,
     * rather than by a narrowed bulk delete: the managed removal still runs
     * cascades and entity listeners, and a row the caller may not change is
     * reported as the absent id it is to them, instead of answering success for
     * a row left in place.
     * </p>
     *
     * @param  repository    the repository field.
     * @param  entityManager the adapter's entity-manager field.
     * @param  id            the repository-facing id expression.
     * @param  domain        the domain type a refusal names.
     * @param  idParam       the method's id parameter.
     * @return               the statement.
     */
    CodeBlock delete(
        final String repository, final String entityManager, final CodeBlock id, final ClassName domain,
        final String idParam) {

        if (!metadata.owned()) {

            return CodeBlock.of("$N.deleteById($L)", repository, id);
        }
        return CodeBlock.of("$N.remove($L.orElseThrow(() -> new $T($T.class, $N)))", entityManager,
            locked(repository, entityManager, id), OwnedRowClassNames.NOT_FOUND_EXCEPTION, domain, idParam);
    }

    /**
     * Refuses a create naming the id of a row the caller may not change.
     *
     * <p>
     * Emitted after the upsert found no writable row: a row with that id still
     * present belongs to another subject, or is shared and read-only to this one,
     * and falling through to the save would merge over it.
     * </p>
     *
     * @param method        the save method being built.
     * @param entityManager the adapter's entity-manager field.
     * @param entityType    the stored entity type.
     * @param id            the repository-facing id expression.
     * @param refusal       the statement reporting the row as absent.
     */
    void refuseForeignRow(
        final MethodSpec.Builder method, final String entityManager, final ClassName entityType, final CodeBlock id,
        final CodeBlock refusal) {

        if (!metadata.owned()) {

            return;
        }
        method.beginControlFlow("if ($N.find($T.class, $L) != null)", entityManager, entityType, id)
            .addStatement(refusal)
            .endControlFlow();
    }

    /**
     * Gives an owned entity's repository the specification lookups its rows are
     * addressed through, when it does not already inherit them from the find-all
     * repository.
     *
     * @param repository the repository type being built.
     * @param mode       which half of the repository is being built.
     * @param ops        the entity's operations.
     */
    void addSpecificationExecutor(
        final TypeSpec.Builder repository, final RepositoryClassGenerator.RepositoryMode mode,
        final CrudOperationSet ops) {

        if (!metadata.owned() || mode.emitsRead() && ops.hasFindAll()) {

            return;
        }
        repository.addSuperinterface(
            ParameterizedTypeName.get(OwnedRowClassNames.JPA_SPECIFICATION_EXECUTOR, metadata.entityTypeName()));
    }

    private ClassName type() {

        return ClassName.get(metadata.packageName(), metadata.entitySimpleName() + SPEC_SUFFIX);
    }
}

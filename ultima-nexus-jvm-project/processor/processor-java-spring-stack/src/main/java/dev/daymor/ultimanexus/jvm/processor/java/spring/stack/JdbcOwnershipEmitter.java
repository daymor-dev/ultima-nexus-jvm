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

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.spring.OwnedRowClassNames;

/**
 * Emits the row-ownership narrowing a generated Spring Data JDBC output
 * adapter applies to every read and every write of an owned entity.
 *
 * <p>
 * Split from the adapter generator because the two answer different
 * questions: that one decides which methods an entity's surface has, this one
 * decides which rows each of them may reach. The adapter reads the caller's
 * scope from the entity's generated {@code {Entity}OwnershipSpec} bean — the
 * same bean the entity's service decides a stored row's owner against, so the
 * two halves of the declaration cannot disagree — and addresses rows through
 * the runtime's {@code JdbcOwnedRows}:
 * </p>
 * <ul>
 * <li>a lookup, an existence check and every filtered read, count and
 * aggregate are narrowed to the read scope;</li>
 * <li>a change or removal by id first locks the row within the writable
 * scope ({@code SELECT … FOR UPDATE}), and answers the same not-found an
 * absent id gives when no row was locked — never a success for a row left
 * untouched, and never a write to a row that left the scope after a check;</li>
 * <li>a create naming the id of a row outside the writable scope is refused
 * the same way, rather than overwriting that row.</li>
 * </ul>
 *
 * <p>
 * For an entity declaring no ownership {@link #applies()} is {@code false} and
 * the generator emits its plain statements.
 * </p>
 *
 * {@snippet :
 *
 * JdbcOwnershipEmitter ownership = new JdbcOwnershipEmitter(metadata);
 * method.addCode(ownership.writableGate(domainType, "id"));
 * }
 *
 * @author Malcolm Rozé
 * @see    JdbcOutputAdapterGenerator
 * @since  0.9.0
 */
final class JdbcOwnershipEmitter {

    /** The injected ownership bean's field. */
    private static final String OWNERSHIP_FIELD = "ownership";

    /** The owned-row access field. */
    private static final String ROWS_FIELD = "ownedRows";

    /** The emitted opening of an owned-row existence check. */
    private static final String EXISTS_BY_ID = "$N.existsById($N, ";

    /** The emitted read scope. */
    private static final String READ_SCOPE = "$N.readScope()";

    /** The trailing argument naming the owner column a scope is matched against. */
    private static final String ROWS_ARGUMENT = ", $N";

    /** The emitted writable scope. */
    private static final String WRITABLE_SCOPE = "$N.writableScope()";

    /** The entity whose rows are narrowed. */
    private final EntityMetadata metadata;

    /**
     * Creates the ownership emission for one entity.
     *
     * @param entityMetadata the entity metadata.
     */
    JdbcOwnershipEmitter(final EntityMetadata entityMetadata) {

        this.metadata = entityMetadata;
    }

    /**
     * Whether the entity's rows belong to a subject at all.
     *
     * @return {@code true} when narrowing applies.
     */
    boolean applies() {

        return metadata.owned();
    }

    /**
     * Declares the ownership bean and the owned-row access on the adapter.
     *
     * @param adapter       the adapter type being built.
     * @param constructor   its constructor, which receives the bean.
     * @param templateField the adapter's aggregate-template field.
     * @param jdbcField     the adapter's named-parameter operations field, which locks a row.
     * @param tenancy       the call confining the rows to the current tenant, empty when nothing is.
     */
    void inject(
        final TypeSpec.Builder adapter, final MethodSpec.Builder constructor, final String templateField,
        final String jdbcField, final CodeBlock tenancy) {

        final ClassName spec = specType();
        final ClassName entityType = metadata.entityTypeName();
        final ParameterizedTypeName rows = ParameterizedTypeName.get(JdbcStackClassNames.JDBC_OWNED_ROWS, entityType);

        adapter.addField(FieldSpec.builder(spec, OWNERSHIP_FIELD, Modifier.PRIVATE, Modifier.FINAL).build())
            .addField(FieldSpec.builder(rows, ROWS_FIELD, Modifier.PRIVATE, Modifier.FINAL).build());
        constructor.addParameter(ParameterSpec.builder(spec, OWNERSHIP_FIELD).addModifiers(Modifier.FINAL).build())
            .addStatement("this.$N = $N", OWNERSHIP_FIELD, OWNERSHIP_FIELD)
            .addStatement("$L$L", ownedRows(templateField, jdbcField, entityType), tenancy);
    }

    // An entity owned through a parent narrows by the parent's own owner and published properties, which the
    // registry resolves from the parent's declaration, so the adapter names none of them.
    private CodeBlock ownedRows(final String templateField, final String jdbcField, final ClassName entityType) {

        if (!metadata.ownership().derived()) {

            return CodeBlock.of("this.$N = new $T<>($N, $N, $T.class, $S, $S, $S)", ROWS_FIELD,
                JdbcStackClassNames.JDBC_OWNED_ROWS, templateField, jdbcField, entityType,
                metadata.ownership().ownerProperty(), metadata.ownership().publishedProperty(),
                metadata.ownership().alsoReadableBy());
        }
        final ClassName parentEntity = metadata.ownerParentReference()
            .map(reference -> reference.relationship().targetEntityType())
            .orElseThrow();

        return CodeBlock.of(
            "this.$N = $T.throughParent($N, $N, $T.class, $T.class, $S, $N.parentPolicy().ownerProperty(), "
                + "$N.parentPolicy().publishedProperty(), $N.parentPolicy().partyAttribute())",
            ROWS_FIELD, JdbcStackClassNames.JDBC_OWNED_ROWS, templateField, jdbcField, entityType, parentEntity,
            metadata.ownership().through(), OWNERSHIP_FIELD, OWNERSHIP_FIELD, OWNERSHIP_FIELD);
    }

    /**
     * The method answering whether the parent an owned child names is writable.
     *
     * @return the method specification, for an entity owned through a parent.
     */
    MethodSpec parentWritable() {

        return MethodSpec.methodBuilder("parentWritable")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(boolean.class)
            .addParameter(ParameterSpec.builder(Object.class, "parentId").addModifiers(Modifier.FINAL).build())
            .addStatement("return $N.parentReachable(parentId, $N.writableScope())", ROWS_FIELD, OWNERSHIP_FIELD)
            .build();
    }

    boolean derived() {

        return metadata.ownership().derived();
    }

    /**
     * Returns the lookup of a row the caller may read.
     *
     * @param  id the id expression.
     * @return    an {@code Optional} of the stored entity.
     */
    CodeBlock findById(final String id) {

        return CodeBlock.of("$N.findById($N, " + READ_SCOPE + ")", ROWS_FIELD, id, OWNERSHIP_FIELD);
    }

    /**
     * Returns whether a row the caller may read exists.
     *
     * @param  id the id expression.
     * @return    the boolean expression.
     */
    CodeBlock existsById(final String id) {

        return CodeBlock.of(EXISTS_BY_ID + READ_SCOPE + ")", ROWS_FIELD, id, OWNERSHIP_FIELD);
    }

    /**
     * Returns whether a row the caller may change exists, locking it until the transaction ends.
     *
     * <p>
     * The following write then changes a row the writable scope still covers: the database decides in the
     * locking read, so a row changing owner in between cannot be written as if it were still the caller's.
     * </p>
     *
     * @param  id the id expression.
     * @return    the boolean expression.
     */
    CodeBlock writable(final String id) {

        return CodeBlock.of("$N.lock($N, " + WRITABLE_SCOPE + ")", ROWS_FIELD, id, OWNERSHIP_FIELD);
    }

    /**
     * Returns the statement refusing a change or removal of a row the caller
     * may not change, reported exactly as an absent id is.
     *
     * @param  domainType the domain type the refusal names.
     * @param  id         the id parameter.
     * @return            the guard.
     */
    CodeBlock writableGate(final ClassName domainType, final String id) {

        return CodeBlock.builder()
            .beginControlFlow("if (!$L)", writable(id))
            .addStatement(notFound(domainType, id))
            .endControlFlow()
            .build();
    }

    /**
     * Returns the statement reporting a row as absent.
     *
     * @param  domainType the domain type the refusal names.
     * @param  id         the id expression.
     * @return            the throw statement's body.
     */
    CodeBlock notFound(final ClassName domainType, final String id) {

        return CodeBlock.of("throw new $T($T.class, $N)", OwnedRowClassNames.NOT_FOUND_EXCEPTION, domainType, id);
    }

    /**
     * Returns the restriction a filtered read, count or aggregate joins to the
     * caller's filter.
     *
     * @return the criteria expression.
     */
    CodeBlock restriction() {

        return CodeBlock.of("$N.restriction(" + READ_SCOPE + ")", ROWS_FIELD, OWNERSHIP_FIELD);
    }

    /**
     * Returns the trailing arguments narrowing a compare-and-set write to the
     * writable scope.
     *
     * @return the arguments, led by a comma.
     */
    CodeBlock conditionalScope() {

        return CodeBlock.of(", " + WRITABLE_SCOPE + ROWS_ARGUMENT, OWNERSHIP_FIELD, ROWS_FIELD);
    }

    /**
     * Returns the trailing arguments narrowing an aggregate to the read scope.
     *
     * @return the arguments, led by a comma.
     */
    CodeBlock aggregateArguments() {

        return CodeBlock.of(", " + READ_SCOPE + ROWS_ARGUMENT, OWNERSHIP_FIELD, ROWS_FIELD);
    }

    private ClassName specType() {

        return ClassName.get(metadata.packageName(),
            metadata.entitySimpleName() + OwnershipSpecResolverGenerator.SUFFIX);
    }
}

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

import java.util.Locale;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.java.spring.OwnedRowClassNames;

/**
 * Emits the row-ownership narrowing a generated jOOQ output adapter applies
 * to every read and every write of an owned entity.
 *
 * <p>
 * Split from the adapter generator because the two answer different
 * questions: that one decides which methods an entity's surface has, this one
 * decides which rows each of them may reach. The adapter reads the caller's
 * scope from the entity's generated {@code {Entity}OwnershipSpec} bean — the
 * same bean the entity's service decides a stored row's owner against — and
 * renders it through the runtime's {@code JooqOwnedRows} against the
 * generated table's own owner field:
 * </p>
 * <ul>
 * <li>a lookup, an existence check and every filtered read, count and
 * aggregate are narrowed to the read scope;</li>
 * <li>a change or removal by id carries the writable scope in its own
 * statement, and answers the same not-found an absent id gives when it
 * matched no row — never a success for a row left untouched;</li>
 * <li>a create naming the id of a row outside the writable scope is refused
 * the same way: the upsert's update applies only within the scope.</li>
 * </ul>
 *
 * {@snippet :
 *
 * JooqOwnershipEmitter ownership = new JooqOwnershipEmitter(metadata, tablesType, "NOTE");
 * method.addCode(ownership.unwrittenGate(domainType, "id", "written"));
 * }
 *
 * @author Malcolm Rozé
 * @see    JooqOutputAdapterGenerator
 * @since  0.9.0
 */
final class JooqOwnershipEmitter {

    /** The injected ownership bean's field. */
    private static final String OWNERSHIP_FIELD = "ownership";

    /** The id column member every generated table carries. */
    private static final String ID_MEMBER = "ID";

    /** The emitted id comparison, joined to the owner condition. */
    private static final String ID_AND_SCOPE = "$T.$L.$L.eq($N).and($L)";

    /** The entity whose rows are narrowed. */
    private final EntityMetadata metadata;

    /** The generated {@code Tables} class. */
    private final ClassName tablesType;

    /** The entity's table constant on {@link #tablesType}. */
    private final String tableConstant;

    /** The narrowing of an entity owned through a parent. */
    private final JooqParentOwnership parentOwnership;

    /**
     * Creates the ownership emission for one entity.
     *
     * @param entityMetadata the entity metadata.
     * @param tables         the generated {@code Tables} class.
     * @param table          the entity's table constant on it.
     */
    JooqOwnershipEmitter(final EntityMetadata entityMetadata, final ClassName tables, final String table) {

        this.metadata = entityMetadata;
        this.tablesType = tables;
        this.tableConstant = table;
        this.parentOwnership = new JooqParentOwnership(entityMetadata, tables, table, OWNERSHIP_FIELD, ID_MEMBER);
    }

    /**
     * The method answering whether the parent an owned child names is writable.
     *
     * @param  dslField the adapter's context field.
     * @return          the method specification, for an entity owned through a parent.
     */
    MethodSpec parentWritable(final String dslField) {

        return parentOwnership.parentWritable(dslField);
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
     * Declares the ownership bean on the adapter.
     *
     * @param adapter     the adapter type being built.
     * @param constructor its constructor, which receives the bean.
     */
    void inject(final TypeSpec.Builder adapter, final MethodSpec.Builder constructor) {

        final ClassName spec = ClassName.get(metadata.packageName(),
            metadata.entitySimpleName() + OwnershipSpecResolverGenerator.SUFFIX);

        adapter.addField(FieldSpec.builder(spec, OWNERSHIP_FIELD, Modifier.PRIVATE, Modifier.FINAL).build());
        constructor.addParameter(ParameterSpec.builder(spec, OWNERSHIP_FIELD).addModifiers(Modifier.FINAL).build())
            .addStatement("this.$N = $N", OWNERSHIP_FIELD, OWNERSHIP_FIELD);
    }

    /**
     * Returns the condition selecting the rows the caller may read.
     *
     * @return the condition expression.
     */
    CodeBlock readable() {

        return scoped("readScope");
    }

    /**
     * Returns the condition selecting the rows the caller may change, which a
     * compare-and-set write joins to its own condition.
     *
     * @return the condition expression.
     */
    CodeBlock writable() {

        return scoped("writableScope");
    }

    /**
     * Returns the by-id condition of a row the caller may read.
     *
     * @param  id the id expression.
     * @return    the condition expression.
     */
    CodeBlock readableRow(final String id) {

        return CodeBlock.of(ID_AND_SCOPE, tablesType, tableConstant, ID_MEMBER, id, readable());
    }

    /**
     * Returns the statement refusing a write that matched no row, reported exactly as an absent id is.
     *
     * <p>
     * The writable scope sits in the writing statement itself — the {@code WHERE} of an update or a
     * delete, the {@code DO UPDATE … WHERE} of the create's upsert — so the database decides whether the
     * row may be changed in the same statement that changes it, and the affected-row count is the answer.
     * A row with that id outside the scope — another subject's, or a shared one read-only to this caller —
     * is left untouched and reported as absent, never as a success.
     * </p>
     *
     * @param  domainType the domain type the refusal names.
     * @param  id         the id expression.
     * @param  written    the local holding the affected-row count.
     * @return            the guard.
     */
    CodeBlock unwrittenGate(final ClassName domainType, final String id, final String written) {

        return CodeBlock.builder()
            .beginControlFlow("if ($N == 0)", written)
            .addStatement(notFound(domainType, id))
            .endControlFlow()
            .build();
    }

    @SuppressWarnings("checkstyle:ReturnCount")
    private CodeBlock scoped(final String scope) {

        if (metadata.ownership().derived()) {

            return parentOwnership.reach(CodeBlock.of("$N.$N()", OWNERSHIP_FIELD, scope));
        }

        if (metadata.ownership().twoParty() || metadata.ownership().grantsReads()) {

            // The second subject and the granted rows reach the statement as a column and the identifier column,
            // which the scope's identifiers of granted rows are matched against.
            return CodeBlock.of("$T.scoped($T.$L.$L, $L, $L, $T.$L.$L, $N.$N())", JooqClassNames.JOOQ_OWNED_ROWS,
                tablesType, tableConstant, ownerMember(),
                optionalMember(publishedMember(), metadata.ownership().publishable()),
                optionalMember(partyMember(), metadata.ownership().twoParty()), tablesType, tableConstant, ID_MEMBER,
                OWNERSHIP_FIELD, scope);
        }

        if (metadata.ownership().publishable()) {

            return CodeBlock.of("$T.scoped($T.$L.$L, $T.$L.$L, $N.$N())", JooqClassNames.JOOQ_OWNED_ROWS, tablesType,
                tableConstant, ownerMember(), tablesType, tableConstant, publishedMember(), OWNERSHIP_FIELD, scope);
        }

        return CodeBlock.of("$T.scoped($T.$L.$L, $N.$N())", JooqClassNames.JOOQ_OWNED_ROWS, tablesType, tableConstant,
            ownerMember(), OWNERSHIP_FIELD, scope);
    }

    /**
     * The condition on the child's rows that selects the ones whose parent the owner owns.
     *
     * @param  ownerParam the name of the variable holding the owner.
     * @return            the condition expression, for an entity owned through a parent.
     */
    CodeBlock ownedBy(final String ownerParam) {

        return parentOwnership.ownedBy(ownerParam);
    }

    private static CodeBlock notFound(final ClassName domainType, final String id) {

        return CodeBlock.of("throw new $T($T.class, $N)", OwnedRowClassNames.NOT_FOUND_EXCEPTION, domainType, id);
    }

    private String ownerMember() {

        return NamingConventions.toSnakeCase(metadata.ownership().ownerProperty()).toUpperCase(Locale.ROOT);
    }

    private CodeBlock optionalMember(final String member, final boolean present) {

        if (!present) {

            return CodeBlock.of("null");
        }
        return CodeBlock.of("$T.$L.$L", tablesType, tableConstant, member);
    }

    private String partyMember() {

        return NamingConventions.toSnakeCase(metadata.ownership().alsoReadableBy()).toUpperCase(Locale.ROOT);
    }

    private String publishedMember() {

        return NamingConventions.toSnakeCase(metadata.ownership().publishedProperty()).toUpperCase(Locale.ROOT);
    }
}

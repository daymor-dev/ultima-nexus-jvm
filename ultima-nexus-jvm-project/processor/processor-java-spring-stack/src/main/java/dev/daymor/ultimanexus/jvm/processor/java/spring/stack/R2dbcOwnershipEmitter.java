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
import java.util.List;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.TargetAccess;

/**
 * Emits the row-ownership narrowing a generated reactive adapter applies to
 * every read.
 *
 * <p>
 * Split from the adapter generator because the two answer different questions:
 * that one decides which methods an entity's surface has, this one decides which
 * rows each of them may return. Keeping the owner predicate in one place is also
 * what stops a single read path being left unnarrowed — the leak such a gap makes
 * is silent.
 * </p>
 *
 * <p>
 * Every criteria expression is chained into the returned publisher rather than
 * resolved before it. The owner comes from the subscriber's context, which does
 * not exist while the publisher is being assembled, so resolving eagerly sees no
 * principal and scopes every caller to the shared rows.
 * </p>
 *
 * {@snippet :
 *
 * CodeBlock criteria = new R2dbcOwnershipEmitter(metadata).idCriteria();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class R2dbcOwnershipEmitter {

    /** The injected resolver field and constructor parameter name. */
    static final String FIELD_NAME = "ownership";

    /** The scope parameter every narrowed method takes, carrying the caller as data. */
    static final String SCOPE_PARAM = "scope";

    /** The field holding the narrowing of a child to the rows whose parent the caller may reach. */
    static final String REACH_FIELD = "parentReach";

    /** The lambda parameter naming the condition on the child admitting the reachable parents' children. */
    private static final String REACHED = "reached";

    /** The lambda parameter naming that condition conjoined with the caller's own filter. */
    private static final String NARROWED = "narrowed";

    /** The {@code id} column the by-id paths compare. */
    private static final String ID_COLUMN = "id";

    /** The id parameter the by-id paths bind. */
    private static final String ID_PARAM = "id";

    /** The entity whose declaration is emitted. */
    private final EntityMetadata metadata;

    /**
     * Creates an emitter for the entity's declared ownership.
     *
     * @param entityMetadata the entity metadata.
     */
    R2dbcOwnershipEmitter(final EntityMetadata entityMetadata) {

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
     * Chooses between an owned counterpart and a plain one.
     *
     * <p>
     * Here rather than at each call site because the choice is one rule applied in several places,
     * and a conditional repeated per site both obscured that and hit the lint ceiling on inline
     * conditionals — which named the right abstraction.
     * </p>
     *
     * @param  ownedType the type for an owned entity.
     * @param  plainType the type for an entity declaring no ownership.
     * @return           the type to emit.
     */
    ClassName either(final ClassName ownedType, final ClassName plainType) {

        if (applies()) {

            return ownedType;
        }

        return plainType;
    }

    /**
     * The injected resolver field.
     *
     * @return the field specification.
     */
    FieldSpec field() {

        return FieldSpec.builder(R2dbcClassNames.R2DBC_OWNERSHIP_RESOLVER, FIELD_NAME, Modifier.PRIVATE, Modifier.FINAL)
            .build();
    }

    /**
     * The injected resolver constructor parameter.
     *
     * @return the parameter specification.
     */
    ParameterSpec parameter() {

        return ParameterSpec.builder(R2dbcClassNames.R2DBC_OWNERSHIP_RESOLVER, FIELD_NAME)
            .addModifiers(Modifier.FINAL)
            .build();
    }

    /**
     * Whether the entity inherits its ownership from a parent rather than
     * carrying an owner of its own.
     *
     * @return {@code true} when every read is narrowed by the parents reached.
     */
    boolean derived() {

        return metadata.ownership().derived();
    }

    /**
     * The field holding the narrowing by the reachable parents.
     *
     * @return the field specification.
     */
    FieldSpec reachField() {

        return FieldSpec.builder(R2dbcClassNames.R2DBC_PARENT_REACH, REACH_FIELD, Modifier.PRIVATE, Modifier.FINAL)
            .build();
    }

    /**
     * The constructor statement building the narrowing by the reachable parents.
     *
     * @param  templateField the adapter's template field name.
     * @return               the assignment statement.
     */
    CodeBlock reachInitializer(final String templateField) {

        final PropertyDescriptor reference = metadata.ownerParentReference().orElseThrow();
        final TargetAccess parent = reference.relationship().targetAccess();

        return CodeBlock.of("this.$N = new $T($N, $N, $S, $T.class, $S, $S, $S)", REACH_FIELD,
            R2dbcClassNames.R2DBC_PARENT_REACH, templateField, FIELD_NAME, parent.entityName(),
            reference.relationship().targetEntityType(), metadata.ownerParentColumn(), parent.ownerColumn(),
            parent.publishedColumn());
    }

    /**
     * Wraps a publisher built from the owner criteria so the criteria it uses
     * are first resolved from the parents the caller reaches.
     *
     * <p>
     * An entity with an owner of its own narrows by a column of its own table, so
     * the criteria are a plain expression and nothing is wrapped. An entity owned
     * through a parent needs the parents' identifiers first, which come from the
     * store, so the publisher is composed after them. Without a caller filter the
     * criteria are exposed to {@code body} as {@code reached}; with one they are
     * already conjoined with it and exposed as {@code narrowed}.
     * </p>
     *
     * @param  filterParam the caller's filter parameter, or {@code null} when the
     *                     read carries none.
     * @param  body        the publisher expression using the owner criteria.
     * @param  many        whether {@code body} is a {@code Flux} rather than a
     *                     {@code Mono}.
     * @return             the expression to return.
     */
    CodeBlock reach(final @Nullable String filterParam, final CodeBlock body, final boolean many) {

        if (!derived()) {

            return body;
        }
        final String compose;

        if (many) {

            compose = "flatMapMany";
        } else {

            compose = "flatMap";
        }

        if (filterParam == null) {

            return CodeBlock.of("$N.reachable($N).$L($N -> $L)", REACH_FIELD, SCOPE_PARAM, compose, REACHED, body);
        }

        return CodeBlock.of("$N.narrow($N, $T.toCriteria($N)).$L($N -> $L)", REACH_FIELD, SCOPE_PARAM,
            R2dbcClassNames.RELATIONAL_CRITERIA_FACTORY, filterParam, compose, NARROWED, body);
    }

    /**
     * The owner criteria for a by-id lookup, combined with the id predicate.
     *
     * @return the criteria expression, emitting a publisher of criteria.
     */
    CodeBlock idCriteria() {

        if (derived()) {

            return CodeBlock.of("$T.where($S).is($N).and($N)", R2dbcClassNames.CRITERIA, ID_COLUMN, ID_PARAM, REACHED);
        }

        return CodeBlock.of("$T.where($S).is($N).and($N.scoped($S, $S, $S, $N))", R2dbcClassNames.CRITERIA, ID_COLUMN,
            ID_PARAM, FIELD_NAME, metadata.entitySimpleName(), metadata.ownerColumn(),
            metadata.ownership().publishedColumn(), SCOPE_PARAM);
    }

    /**
     * The owner criteria alone, for a read carrying no caller filter.
     *
     * @return the criteria expression, emitting a publisher of criteria.
     */
    CodeBlock scopedCriteria() {

        if (derived()) {

            return CodeBlock.of("$N", REACHED);
        }

        return CodeBlock.of("$N.scoped($S, $S, $S, $N)", FIELD_NAME, metadata.entitySimpleName(),
            metadata.ownerColumn(), metadata.ownership().publishedColumn(), SCOPE_PARAM);
    }

    /**
     * The caller's filter narrowed to the rows the subscriber may reach.
     *
     * @param  filterParam the filter parameter's name.
     * @return             the criteria expression, emitting a publisher of
     *                     criteria.
     */
    CodeBlock narrowedCriteria(final String filterParam) {

        if (derived()) {

            return CodeBlock.of("$N", NARROWED);
        }

        return CodeBlock.of("$N.narrow($S, $S, $S, $N, $T.toCriteria($N))", FIELD_NAME, metadata.entitySimpleName(),
            metadata.ownerColumn(), metadata.ownership().publishedColumn(), SCOPE_PARAM,
            R2dbcClassNames.RELATIONAL_CRITERIA_FACTORY, filterParam);
    }

    /**
     * The criteria a read applies, chosen by whether it carries a caller filter.
     *
     * @param  filtered    whether the read carries a filter to compose with.
     * @param  filterParam the filter parameter's name.
     * @return             the criteria expression.
     */
    CodeBlock criteriaFor(final boolean filtered, final String filterParam) {

        if (filtered) {

            return narrowedCriteria(filterParam);
        }

        return scopedCriteria();
    }

    /**
     * The scope parameter a narrowed port method declares.
     *
     * <p>
     * Declared first in the signature, matching the owned ports: the scope is what
     * the method is narrowed by, so it reads before what is being looked up.
     * </p>
     *
     * @return the parameter specification.
     */
    ParameterSpec scopeParameter() {

        return ParameterSpec.builder(R2dbcClassNames.OWNERSHIP_SCOPE, SCOPE_PARAM).addModifiers(Modifier.FINAL).build();
    }

    /**
     * The generated entity type the narrowing applies to.
     *
     * @return the entity type name.
     */
    ClassName entityType() {

        return metadata.entityTypeName();
    }

    /**
     * The by-id write ports this entity fulfils.
     *
     * <p>
     * An owned entity fulfils one port covering update, delete and exists, because the three have to
     * narrow on the same scope — a write reachable through an unnarrowed path is a way round the
     * narrowing. An entity declaring no ownership fulfils them individually, exactly as before.
     * An entity that can be updated also fulfils the compare-and-set port, in its owned or plain
     * shape.
     * </p>
     *
     * @param  ops        the entity's operation set.
     * @param  entityType the entity type.
     * @param  idType     the entity's id type.
     * @return            the ports to implement, empty when the entity has no by-id write.
     */
    List<TypeName> writePorts(final CrudOperationSet ops, final ClassName entityType, final TypeName idType) {

        final boolean anyByIdWrite
            = ops.hasExistsById() || ops.hasUpdateById() || ops.hasPatchById() || ops.hasDeleteById();

        if (!anyByIdWrite) {

            return List.of();
        }

        final List<TypeName> ports = new ArrayList<>();

        if (ops.hasUpdateById()) {

            ports.add(ParameterizedTypeName.get(either(R2dbcClassNames.REACTIVE_OUTPUT_PORT_UPDATE_BY_ID_IF_OWNED,
                R2dbcClassNames.REACTIVE_OUTPUT_PORT_UPDATE_BY_ID_IF), idType, entityType));
        }

        if (applies()) {

            ports.add(
                ParameterizedTypeName.get(R2dbcClassNames.REACTIVE_OUTPUT_PORT_WRITE_BY_ID_OWNED, idType, entityType));

            return ports;
        }
        ports.add(ParameterizedTypeName.get(R2dbcClassNames.REACTIVE_OUTPUT_PORT_EXISTS_BY_ID, idType));

        if (ops.hasUpdateById()) {

            ports.add(ParameterizedTypeName.get(R2dbcClassNames.REACTIVE_OUTPUT_PORT_UPDATE_BY_ID, idType, entityType));
        }

        if (ops.hasDeleteById()) {

            ports.add(ParameterizedTypeName.get(R2dbcClassNames.REACTIVE_OUTPUT_PORT_DELETE_BY_ID, idType));
        }

        return ports;
    }
}

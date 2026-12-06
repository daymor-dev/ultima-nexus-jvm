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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Locale;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.StoreClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.integration.EmitterFields;

/**
 * Decides which RFC 7232 conditional-read suites an entity gets and emits
 * their back door.
 *
 * <p>
 * The framework stamps an {@code ETag} on a read only when the entity
 * is optimistic-lock versioned and a {@code Last-Modified} only when it
 * is auditable. The ETag, ETag-after-mutation and Last-Modified suites are
 * therefore separate mixins, each generated only for an entity that carries
 * the validator it asserts, rather than one suite that skips at run time.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ConditionalRequestAccessMethods {

    /** Codegen literal opening a JPA try-with-resources EntityManager block. */
    private static final String EM_OPEN = "try (var em = emf.createEntityManager())";

    /** Codegen literal beginning a JPA transaction. */
    private static final String EM_TX_BEGIN = "em.getTransaction().begin()";

    /** Codegen literal committing a JPA transaction. */
    private static final String EM_TX_COMMIT = "em.getTransaction().commit()";

    /** Method-parameter name carrying the target-entity id path segment. */
    private static final String ID_PATH_PARAM = "idPath";

    /** The id property the reactive back door selects the row by. */
    private static final String ID_FIELD = "id";

    /** The value the back door writes. */
    private static final String MUTATED = "Mutated value";

    private ConditionalRequestAccessMethods() {

        // Not instantiable
    }

    /**
     * Emits the conditional-request surface for the entity: the
     * shared {@code mutateAndPersistEntity} back door (needed by the
     * read suite and reused by the write suite), the read-side
     * validator gates when the read suite applies, and the write-side
     * {@code If-Match} suite via {@link ConditionalWriteAccessMethods}.
     *
     * @param typeBuilder the FT class builder
     * @param metadata    the entity metadata
     * @param flags       the resolved surface flags
     * @param store       how the entity is stored, which names the jOOQ {@code Tables} class the back door writes
     */
    static void addAll(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final ControllerSurfaceFlags flags,
        final LinkSeedShape store) {

        final boolean readApplies = readApplies(flags);
        final boolean writeApplies = ConditionalWriteAccessMethods.applies(metadata, flags);

        if (readApplies || writeApplies) {

            typeBuilder.addMethod(mutateAndPersistEntityMethod(metadata, store));
        }
        ConditionalWriteAccessMethods.addAll(typeBuilder, metadata, flags);
    }

    /**
     * Returns whether the read-side conditional suite applies — the
     * entity carries an RFC 7232 validator and exposes a by-id read.
     *
     * @param  flags the resolved surface flags
     * @return       {@code true} when the read suite applies
     */
    static boolean readApplies(final ControllerSurfaceFlags flags) {

        return flags.hasConditionalRequest() && flags.reads().hasFindById();
    }

    /**
     * Returns whether the {@code ETag} suite applies: the read-side suite exists and the entity is optimistic-lock
     * versioned, the only entity the framework stamps an {@code ETag} on.
     *
     * @param  flags the resolved surface flags
     * @return       {@code true} when reads carry an {@code ETag}
     */
    static boolean etagApplies(final ControllerSurfaceFlags flags) {

        return readApplies(flags) && flags.contract().isVersioned();
    }

    /**
     * Returns whether the {@code ETag}-after-mutation suite applies: reads carry an {@code ETag} and a back-door
     * mutation is visible on the next read, which a {@code @Cached} entity's response cache prevents.
     *
     * @param  flags the resolved surface flags
     * @return       {@code true} when the back-door mutation changes the {@code ETag} immediately
     */
    static boolean etagMutationApplies(final ControllerSurfaceFlags flags) {

        return etagApplies(flags) && !flags.behaviour().isCached();
    }

    /**
     * Returns whether the {@code Last-Modified} suite applies: the read-side suite exists and the entity is
     * auditable, the only entity the framework stamps a {@code Last-Modified} on.
     *
     * @param  flags the resolved surface flags
     * @return       {@code true} when reads carry a {@code Last-Modified}
     */
    static boolean lastModifiedApplies(final ControllerSurfaceFlags flags) {

        return readApplies(flags) && flags.contract().isAuditable();
    }

    private static MethodSpec mutateAndPersistEntityMethod(final EntityMetadata metadata, final LinkSeedShape store) {

        final MethodSpec.Builder method = MethodSpec.methodBuilder("mutateAndPersistEntity")
            .addModifiers(Modifier.PUBLIC)
            .returns(void.class)
            .addParameter(String.class, ID_PATH_PARAM, Modifier.FINAL);
        final String mutatableField = EmitterFields.firstMutableStringField(metadata);

        final MethodSpec back;

        if (metadata.adapterPlan().hasR2dbcOutput()) {

            back = reactiveMutation(method, metadata, mutatableField);
        } else if (metadata.adapterPlan().hasJdbcOutput()) {

            back = jdbcMutation(method, metadata, mutatableField);
        } else if (store.jooq()) {

            back = jooqMutation(method, metadata, mutatableField, store.tablesPackage());
        } else {

            back = jpaMutation(method, metadata, mutatableField);
        }
        return back;
    }

    // The store is the one the application writes through: a JPA entity manager is not on the reactive class path.
    // Updating the entity as read bumps a versioned row's version, as another client's write would.
    private static MethodSpec reactiveMutation(
        final MethodSpec.Builder method, final EntityMetadata metadata, final @Nullable String field) {

        final ClassName entityType = metadata.entityTypeName();
        method.addStatement(
            "final $T loaded = $T.requireNonNull(r2dbcTemplate.selectOne($T.query($T.where($S).is($T.fromString($N))),"
                + " $T.class).block())",
            entityType, SpringTestClassNames.OBJECTS, StoreClassNames.RELATIONAL_QUERY,
            StoreClassNames.RELATIONAL_CRITERIA, ID_FIELD, SpringTestClassNames.UUID, ID_PATH_PARAM, entityType);

        if (field == null) {

            return method.addStatement("r2dbcTemplate.update(loaded).block()").build();
        }
        return method.addStatement("r2dbcTemplate.update(loaded.toBuilder().$N($S).build()).block()", field, MUTATED)
            .build();
    }

    private static MethodSpec jdbcMutation(
        final MethodSpec.Builder method, final EntityMetadata metadata, final @Nullable String field) {

        final ClassName entityType = metadata.entityTypeName();
        method.addStatement("final $T loaded = $T.requireNonNull(jdbcTemplate.findById($T.fromString($N), $T.class))",
            entityType, SpringTestClassNames.OBJECTS, SpringTestClassNames.UUID, ID_PATH_PARAM, entityType);

        if (field == null) {

            return method.addStatement("jdbcTemplate.save(loaded)").build();
        }
        return method.addStatement("jdbcTemplate.save(loaded.toBuilder().$N($S).build())", field, MUTATED).build();
    }

    // The write another client would make, straight through the DSL: the named column is rewritten and, for an
    // auditable
    // row, the last-modification instant moves with it, as any write through the adapter moves it.
    private static MethodSpec jooqMutation(
        final MethodSpec.Builder method, final EntityMetadata metadata, final @Nullable String field,
        final String tablesPackage) {

        final ClassName tables = ClassName.get(tablesPackage, "Tables");
        final String table = NamingConventions.toSnakeCase(metadata.entitySimpleName()).toUpperCase(Locale.ROOT);
        final CodeBlock.Builder update = CodeBlock.builder().add("dsl.update($T.$L)\n", tables, table);

        if (field != null) {

            update.add("    .set($T.$L.$L, $S)\n", tables, table,
                NamingConventions.toSnakeCase(field).toUpperCase(Locale.ROOT), MUTATED);
        }

        if (metadata.auditable()) {

            update.add("    .set($T.$L.LAST_MODIFIED_AT, $T.now($T.UTC))\n", tables, table, OffsetDateTime.class,
                ZoneOffset.class);
        }

        if (field == null && !metadata.auditable()) {

            update.add("    .set($T.$L.ID, $T.$L.ID)\n", tables, table, tables, table);
        }
        return method.addStatement(
            update
                .add("    .where($T.$L.ID.eq($T.fromString($N)))\n    .execute()", tables, table,
                    SpringTestClassNames.UUID, ID_PATH_PARAM)
                .build())
            .build();
    }

    private static MethodSpec jpaMutation(
        final MethodSpec.Builder method, final EntityMetadata metadata, final @Nullable String field) {

        final ClassName entityType = metadata.entityTypeName();
        method.beginControlFlow(EM_OPEN)
            .addStatement(EM_TX_BEGIN)
            .addStatement("final $T loaded = em.find($T.class, $T.fromString(idPath))", entityType, entityType,
                ClassName.get("java.util", "UUID"));

        if (field == null) {

            method.addStatement("em.merge(loaded)");
        } else {

            method.addStatement("em.merge(loaded.toBuilder().$N($S).build())", field, MUTATED);
        }
        return method.addStatement(EM_TX_COMMIT).endControlFlow().build();
    }
}

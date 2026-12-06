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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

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

/**
 * Emits the {@code FTFullTextSearchTest} template-method overrides on a
 * generated {@code {Entity}FT} for an entity opting into PostgreSQL
 * full-text search.
 *
 * <p>
 * The generated {@code seedSearchDataset()} persists three rows whose
 * resolved searchable field carries the term once, several times (the
 * relevance-ranked top row), and not at all. The generated
 * {@code searchScenario()} pins the term, the total / match counts, a
 * non-matching term, and the top-ranked row's field and value.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class FullTextSearchAccessMethods {

    /** Suffix of the generated Spring Data repository bean. */
    private static final String REPOSITORY_SUFFIX = "Repository";

    /** Statement posting one search row through the application's own create endpoint. */
    private static final String POST_SEARCH_ROW
        = "requestClient().post().uri(getBasePath()).contentType($T.APPLICATION_JSON).body($L)"
            + ".exchange().expectStatus().is2xxSuccessful()";

    /** Suffix appended to the {@code TestDataBuilder} factory class. */
    private static final String BUILDER_SUFFIX = "TestDataBuilder";

    /** The term the matching rows carry. */
    private static final String TERM = "rocket";

    /** A term present in none of the seeded rows. */
    private static final String NO_MATCH_TERM = "spaceship";

    /** Searchable value carried by the single-mention row. */
    private static final String SINGLE_MENTION = "rocket primer";

    /** Searchable value carried by the multi-mention row (ranks highest). */
    private static final String DENSE_MENTION = "rocket rocket rocket deep dive";

    /** Searchable value carried by the non-matching row. */
    private static final String NON_MATCHING = "cooking with herbs";

    /** The searchable value of each seeded row, in seed order. */
    private static final List<String> ROW_VALUES = List.of(SINGLE_MENTION, DENSE_MENTION, NON_MATCHING);

    /** Total rows the seed persists. */
    private static final long TOTAL_ROWS = 3L;

    /** Rows whose searchable field matches the term. */
    private static final long MATCH_ROWS = 2L;

    private FullTextSearchAccessMethods() {

        // Not instantiable
    }

    /**
     * Returns whether the full-text-search suite should be mixed in.
     *
     * @param  flags the resolved surface flags
     * @param  plan  the resolved full-text-search plan, or {@code null}
     * @return       {@code true} when the suite applies
     */
    static boolean applies(final ControllerSurfaceFlags flags, @Nullable final FullTextSearchPlan plan) {

        return flags.queries().hasFullTextSearch() && flags.reads().hasFindAll() && plan != null;
    }

    /**
     * Adds the full-text-search template-method overrides to the
     * builder when the suite applies; otherwise leaves the builder
     * untouched.
     *
     * @param typeBuilder the FT class builder
     * @param metadata    the entity metadata
     * @param flags       the resolved surface flags
     * @param plan        the resolved full-text-search plan, or
     *                    {@code null}
     * @param target      where the seeded rows are written
     */
    static void addAll(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final ControllerSurfaceFlags flags,
        @Nullable final FullTextSearchPlan plan, final SeedTarget target) {

        if (!applies(flags, plan)) {

            return;
        }
        final ClassName builderType
            = ClassName.get(metadata.entityTypeName().packageName(), metadata.entitySimpleName() + BUILDER_SUFFIX);

        typeBuilder.addMethod(seedSearchDatasetMethod(builderType, metadata, plan, flags, target));
        typeBuilder.addMethod(searchScenarioMethod(plan));
    }

    private static MethodSpec seedSearchDatasetMethod(
        final ClassName builderType, final EntityMetadata metadata, final FullTextSearchPlan plan,
        final ControllerSurfaceFlags flags, final SeedTarget target) {

        final String simpleName = metadata.entitySimpleName();

        final MethodSpec.Builder method
            = MethodSpec.methodBuilder("seedSearchDataset").addModifiers(Modifier.PUBLIC).returns(void.class);
        final boolean hasSave = flags.writes().hasSave();

        if (hasSave && metadata.adapterPlan().seededOverHttp()) {

            persistViaHttp(method, metadata, plan);
            return method.build();
        }
        final List<CodeBlock> rows = new ArrayList<>(ROW_VALUES.size());

        for (int row = 0; row < ROW_VALUES.size(); row++) {

            rows.add(rowBuilder(SeedRows.entity(builderType, simpleName, row), plan, ROW_VALUES.get(row)));
        }

        if (hasSave) {

            final String repositoryField = repositoryFieldName(simpleName);

            for (final CodeBlock row: rows) {

                method.addStatement("$N.save($L)", repositoryField, SeedExpression.mapIfNeeded(row, target.mapSeed()));
            }
        } else {

            // The application creates no row, so the rows go straight into the store the suite cleans.
            FtStoreSeeding.storeAll(method, target.store(),
                rows.stream().map(row -> FtStoreSeeding.Row.of(metadata, row)).toList());
        }
        return method.build();
    }

    // A reactive entity has no blocking repository and no entity manager, so its store is reachable
    // only through the running application: each row is a real POST, with the searchable field
    // overridden in the request body so the three rows carry the term the scenario expects.
    private static void persistViaHttp(
        final MethodSpec.Builder method, final EntityMetadata metadata, final FullTextSearchPlan plan) {

        for (int row = 0; row < ROW_VALUES.size(); row++) {

            final String body
                = SeedRows.body(metadata, row, Map.of(plan.searchableField(), '"' + ROW_VALUES.get(row) + '"'));
            method.addStatement(POST_SEARCH_ROW, SpringTestClassNames.MEDIA_TYPE,
                OwnedParentAccessMethods.named(metadata, CodeBlock.of("$S", body)));
        }
    }

    private static CodeBlock rowBuilder(final CodeBlock row, final FullTextSearchPlan plan, final String value) {

        return CodeBlock.of("$L.toBuilder().$N($S).build()", row, plan.searchableField(), value);
    }

    private static MethodSpec searchScenarioMethod(final FullTextSearchPlan plan) {

        return MethodSpec.methodBuilder("searchScenario")
            .addModifiers(Modifier.PUBLIC)
            .returns(SpringTestClassNames.FT_SEARCH_SCENARIO)
            .addStatement("return new $T($S, $LL, $LL, $S, $S, $S)", SpringTestClassNames.FT_SEARCH_SCENARIO, TERM,
                TOTAL_ROWS, MATCH_ROWS, NO_MATCH_TERM, plan.searchableField(), DENSE_MENTION)
            .build();
    }

    private static String repositoryFieldName(final String simpleName) {

        return NamingConventions.decapitalize(simpleName) + REPOSITORY_SUFFIX;
    }
}

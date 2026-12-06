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

import java.util.Locale;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.StoreClassNames;

/**
 * Contributes the autowired fields a jOOQ-persisted entity's generated
 * functional test needs.
 *
 * <p>
 * Two of them: the DSL context the suite truncates its table through,
 * and — when the domain model and the entity are distinct types — the
 * entity mapper the seed crosses on its way to a domain-typed output
 * port.
 * </p>
 *
 * {@snippet :
 * JooqTestFields.addTo(typeBuilder, true, entityMapperType);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class JooqTestFields {

    /** The autowired jOOQ DSL-context field. */
    static final String DSL_FIELD = "dsl";

    /** The autowired entity-mapper field the seed is mapped through. */
    private static final String SEED_MAPPER_FIELD = "seedEntityMapper";

    private JooqTestFields() {

        // Not instantiable
    }

    /**
     * Adds the DSL context of a jOOQ-persisted entity and the seed's entity
     * mapper of any entity whose output port speaks the domain model.
     *
     * @param typeBuilder      the test class under construction.
     * @param jooq             whether the entity is persisted through jOOQ.
     * @param seedEntityMapper the seed's entity mapper, or {@code null}.
     */
    static
        void addTo(final TypeSpec.Builder typeBuilder, final boolean jooq, @Nullable final ClassName seedEntityMapper) {

        if (jooq) {

            typeBuilder.addField(autowiredField(StoreClassNames.DSL_CONTEXT, DSL_FIELD));
        }

        if (seedEntityMapper != null) {

            typeBuilder.addField(autowiredField(seedEntityMapper, SEED_MAPPER_FIELD));
        }
    }

    /**
     * Returns the statement that empties the entity's table directly,
     * or {@code null} when the suite cleans up some other way.
     *
     * <p>
     * R2DBC belongs here even though it is seeded over HTTP: it has a
     * real table, so it must be truncated between tests, or rows
     * accumulate and every assertion about how many rows a page holds
     * becomes a lie.
     * </p>
     *
     * @param  metadata      the entity metadata.
     * @param  jooq          whether the entity is persisted through jOOQ.
     * @param  tablesPackage the package holding the generated
     *                       {@code Tables} class.
     * @return               the truncate statement, or {@code null}.
     */
    static @Nullable
        CodeBlock directTruncate(final EntityMetadata metadata, final boolean jooq, final String tablesPackage) {

        final CodeBlock truncate;

        if (jooq) {

            final ClassName tables = ClassName.get(tablesPackage, "Tables");
            final String tableConstant
                = NamingConventions.toSnakeCase(metadata.entitySimpleName()).toUpperCase(Locale.ROOT);
            truncate = CodeBlock.of("dsl.deleteFrom($T.$L).execute()", tables, tableConstant);
        } else if (metadata.adapterPlan().hasR2dbcOutput()) {

            truncate = CodeBlock.of("r2dbcTemplate.delete($T.class).all().block()", metadata.entityTypeName());
        } else if (metadata.adapterPlan().hasJdbcOutput()) {

            truncate = CodeBlock.of("jdbcTemplate.deleteAll($T.class)", metadata.entityTypeName());
        } else {

            truncate = null;
        }
        return truncate;
    }

    private static FieldSpec autowiredField(final TypeName type, final String name) {

        return FieldSpec.builder(type, name, Modifier.PRIVATE).addAnnotation(SpringTestClassNames.AUTOWIRED).build();
    }
}

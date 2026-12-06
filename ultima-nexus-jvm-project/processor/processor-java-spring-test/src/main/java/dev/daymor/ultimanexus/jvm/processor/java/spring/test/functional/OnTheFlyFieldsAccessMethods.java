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

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.integration.EmitterFields;

/**
 * Emits the {@code FTOnTheFlyFieldsTest} template-method override on a
 * generated {@code {Entity}FT} for an entity opting into querying via
 * {@code @Queryable}.
 *
 * <p>
 * The generated {@code seedOnTheFlyRow()} persists exactly one row with
 * a chosen plain-{@code String} scalar set to a known value, then
 * returns the row's id, that field's name, its value, and an unknown
 * field name so the mixin can project {@code ?fields=id,<field>} by id,
 * {@code ?fields=<field>} as a page, and assert that
 * {@code ?fields=<field>,<unknown>} is rejected with a 400.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class OnTheFlyFieldsAccessMethods {

    /** Suffix of the generated Spring Data repository bean. */
    private static final String REPOSITORY_SUFFIX = "Repository";

    /** Suffix appended to the {@code TestDataBuilder} factory class. */
    private static final String BUILDER_SUFFIX = "TestDataBuilder";

    /** The known value seeded into the projected field. */
    private static final String FIELD_VALUE = "OnTheFlyValue";

    /** A field name that does not exist on any entity, driving the 400 case. */
    private static final String UNKNOWN_FIELD = "doesNotExist";

    /** Codegen literal opening a JPA try-with-resources EntityManager block. */
    private static final String EM_OPEN = "try (var em = emf.createEntityManager())";

    /** Codegen literal beginning a JPA transaction. */
    private static final String EM_TX_BEGIN = "em.getTransaction().begin()";

    /** Codegen literal committing a JPA transaction. */
    private static final String EM_TX_COMMIT = "em.getTransaction().commit()";

    private OnTheFlyFieldsAccessMethods() {

        // Not instantiable
    }

    /**
     * Returns whether the on-the-fly projection suite should be mixed
     * in: querying is enabled (so the {@code ?fields=} handlers are
     * woven), both parameterised endpoints exist (the by-id and page
     * cases each need their base handler registered), and a seedable +
     * readable plain-{@code String} leaf is available.
     *
     * @param  metadata the entity metadata
     * @param  flags    the resolved surface flags
     * @return          {@code true} when the suite applies
     */
    static boolean applies(final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        // Mirrors the controller: the on-the-fly ?fields= handlers are only woven for a JPA-backed
        // entity, so asserting them on another store would test a route the app never publishes.
        return flags.queries().hasQuerySurface()
            && flags.reads().hasFindById()
            && flags.reads().hasFindAll()
            && metadata.adapterPlan().hasJpaOutput()
            && projectableField(metadata) != null;
    }

    /**
     * Adds the on-the-fly projection template-method override to the
     * builder when the suite applies; otherwise leaves the builder
     * untouched.
     *
     * @param typeBuilder the FT class builder
     * @param metadata    the entity metadata
     * @param flags       the resolved surface flags
     */
    static void addAll(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        if (!applies(metadata, flags)) {

            return;
        }
        typeBuilder.addMethod(seedOnTheFlyRowMethod(metadata, flags));
    }

    private static MethodSpec seedOnTheFlyRowMethod(final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        final String simpleName = metadata.entitySimpleName();
        final ClassName builderType
            = ClassName.get(metadata.entityTypeName().packageName(), simpleName + BUILDER_SUFFIX);
        final String field = projectableField(metadata);
        final MethodSpec.Builder method = MethodSpec.methodBuilder("seedOnTheFlyRow")
            .addModifiers(Modifier.PUBLIC)
            .returns(SpringTestClassNames.FT_ON_THE_FLY_SCENARIO);

        // The row is stored with the parents it must reference, like every other seed: an entity owned through a
        // parent is readable only through that parent, so a row stored without one is nobody's and the narrowed
        // projection rightly does not return it.
        final CodeBlock row = SeedExpression.withStoredParents(
            CodeBlock.of("$T.a$L().toBuilder().$N($S).build()", builderType, simpleName, field, FIELD_VALUE),
            builderType, metadata);

        if (flags.writes().hasSave()) {

            method.addStatement("final $T id = $N.save($L).getId()", metadata.boxedIdType(),
                repositoryFieldName(simpleName), row);
        } else {

            method.beginControlFlow(EM_OPEN)
                .addStatement(EM_TX_BEGIN)
                .addStatement("final var entity = $L", row)
                .addStatement("em.persist(entity)")
                .addStatement(EM_TX_COMMIT)
                .addStatement("final $T id = entity.getId()", metadata.boxedIdType())
                .endControlFlow();
        }
        method.addStatement("return new $T(id.toString(), $S, $S, $S)", SpringTestClassNames.FT_ON_THE_FLY_SCENARIO,
            field, FIELD_VALUE, UNKNOWN_FIELD);
        return method.build();
    }

    private static @Nullable String projectableField(final EntityMetadata metadata) {

        for (final PropertyDescriptor property: metadata.properties()) {

            if (EmitterFields.isPlainStringBodyField(property)
                && EmitterFields.isWritableBodyScalar(metadata, property)
                && !EmitterFields.isOwnerProperty(metadata, property)) {

                return property.fieldName();
            }
        }
        return null;
    }

    private static String repositoryFieldName(final String simpleName) {

        return NamingConventions.decapitalize(simpleName) + REPOSITORY_SUFFIX;
    }
}

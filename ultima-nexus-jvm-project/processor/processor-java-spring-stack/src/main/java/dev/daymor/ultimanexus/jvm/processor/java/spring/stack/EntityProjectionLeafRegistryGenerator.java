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

import java.util.Map;
import java.util.Set;

import javax.annotation.processing.Generated;
import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.projection.ProjectionLeafCatalogue;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;

/**
 * Generates a per-entity {@code {Entity}ProjectionLeafRegistry}
 * class holding a single
 * {@code public static final ProjectionLeafRegistry INSTANCE}
 * constant populated from the
 * {@link ProjectionLeafCatalogue#directLeaves() directly
 * projectable leaves}.
 *
 * <p>
 * The generated registry is consumed at runtime by the
 * on-the-fly {@code ?fields=} resolver: for each
 * {@code ?fields=} value the request handler asks the registry
 * to find a matching {@code Registration} (by either the
 * camelConcat record-component spelling or the dotted URL
 * spelling — the registry handles both); a hit returns the
 * dotted JPQL select expression and the join-prefix set the
 * resolver passes to {@code ProjectionCriteriaSupport}; a miss
 * is reported back to the handler as a 400.
 * </p>
 *
 * <p>
 * The class is constants-only: a private constructor (PMD
 * {@code UncommentedEmptyMethodBody}-friendly) and a single
 * {@code INSTANCE} field. When the catalogue exposes no leaves
 * (an entity with no scalar properties at all — vanishingly rare
 * in practice), the field initialises to
 * {@code ProjectionLeafRegistry.empty()} so the cost of the
 * leaf-free path stays one static read of the singleton.
 * </p>
 *
 * {@snippet :
 *
 * EntityProjectionLeafRegistryGenerator gen = new EntityProjectionLeafRegistryGenerator(metadata, config, "proc.Name");
 *
 * JavaFile file = gen.generate();
 *
 * // Produces, e.g. for Department (Department.company: Company, with @Filter(traversable=true) on company):
 * // public final class DepartmentProjectionLeafRegistry {
 * //
 * // public static final ProjectionLeafRegistry INSTANCE
 * // = new ProjectionLeafRegistry(Map.ofEntries(
 * // Map.entry("id", new ProjectionLeafRegistry.Registration("c.id", Set.of())),
 * // Map.entry("name", new ProjectionLeafRegistry.Registration("c.name", Set.of())),
 * // Map.entry("companyId", new ProjectionLeafRegistry.Registration("c.company.id", Set.of())),
 * // Map.entry("companyName", new ProjectionLeafRegistry.Registration("company.name", Set.of("company")))));
 * //
 * // private DepartmentProjectionLeafRegistry() { /* Not instantiable * / }
 * // }
 * }
 *
 * @author Malcolm Rozé
 * @see    ProjectionLeafCatalogue
 * @since  0.9.0
 */
public final class EntityProjectionLeafRegistryGenerator {

    /** FQN of the runtime registry type the generated constant is bound to. */
    private static final ClassName PROJECTION_LEAF_REGISTRY
        = ClassName.get("dev.daymor.ultimanexus.jvm.application.contract.projection", "ProjectionLeafRegistry");

    /** FQN of the registration record nested inside the runtime registry type. */
    private static final ClassName REGISTRATION = PROJECTION_LEAF_REGISTRY.nestedClass("Registration");

    /** FQN of {@code java.util.Map}. */
    private static final ClassName MAP = ClassName.get(Map.class);

    /** FQN of {@code java.util.Set}. */
    private static final ClassName SET = ClassName.get(Set.class);

    /** Annotation member {@code "value"}. */
    private static final String VALUE = "value";

    /** Entity metadata supplied to {@link ProjectionLeafCatalogue#of(EntityMetadata, QueryConfig)}. */
    private final EntityMetadata metadata;

    /** Query configuration supplied to {@link ProjectionLeafCatalogue#of(EntityMetadata, QueryConfig)}. */
    private final QueryConfig config;

    /** Canonical processor name written to {@code @Generated}. */
    private final String processorName;

    /**
     * Creates a new projection-leaf-registry generator.
     *
     * @param entityMetadata the entity metadata; the
     *                       {@link ProjectionLeafCatalogue} is built
     *                       from this and {@code queryConfig}.
     * @param queryConfig    the query configuration; must be
     *                       {@linkplain QueryConfig#enabled() enabled}.
     * @param processorName  the canonical processor name written to
     *                       {@code @Generated}.
     */
    public EntityProjectionLeafRegistryGenerator(
        final EntityMetadata entityMetadata, final QueryConfig queryConfig, final String processorName) {

        this.metadata = entityMetadata;
        this.config = queryConfig;
        this.processorName = processorName;
    }

    /**
     * Generates the projection-leaf-registry class as a
     * {@link JavaFile}.
     *
     * @return                       the generated Java file.
     * @throws IllegalStateException if {@link QueryConfig#enabled()}
     *                               is {@code false}.
     */
    public JavaFile generate() {

        if (!config.enabled()) {

            throw new IllegalStateException("QueryConfig must be enabled to generate the projection-leaf registry");
        }
        final ProjectionLeafCatalogue catalogue = ProjectionLeafCatalogue.of(metadata, config);
        final FieldSpec instance
            = FieldSpec.builder(PROJECTION_LEAF_REGISTRY, "INSTANCE", Modifier.PUBLIC, Modifier.STATIC, Modifier.FINAL)
                .initializer(buildInitializer(catalogue))
                .build();

        final MethodSpec privateConstructor
            = MethodSpec.constructorBuilder().addModifiers(Modifier.PRIVATE).addCode("// Not instantiable\n").build();

        final TypeSpec type = TypeSpec.classBuilder(config.projectionLeafRegistrySimpleName())
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(generatedAnnotation())
            .addField(instance)
            .addMethod(privateConstructor)
            .build();

        return JavaFile.builder(config.packageName(), type).indent("    ").skipJavaLangImports(true).build();
    }

    private static CodeBlock buildInitializer(final ProjectionLeafCatalogue catalogue) {

        final Map<String, ProjectionLeafCatalogue.ResolvedLeaf> leaves = catalogue.directLeaves();

        if (leaves.isEmpty()) {

            return CodeBlock.of("$T.empty()", PROJECTION_LEAF_REGISTRY);
        }
        final CodeBlock.Builder map = CodeBlock.builder().add("new $T($T.ofEntries(", PROJECTION_LEAF_REGISTRY, MAP);
        boolean first = true;

        for (final Map.Entry<String, ProjectionLeafCatalogue.ResolvedLeaf> entry: leaves.entrySet()) {

            if (!first) {

                map.add(", ");
            }
            map.add("$T.entry($S, new $T($S, $L))", MAP, entry.getKey(), REGISTRATION,
                entry.getValue().selectExpression(), joinPathsLiteral(entry.getValue().joinPaths()));
            first = false;
        }
        return map.add("))").build();
    }

    private static CodeBlock joinPathsLiteral(final Set<String> joinPaths) {

        if (joinPaths.isEmpty()) {

            return CodeBlock.of("$T.of()", SET);
        }
        final CodeBlock.Builder builder = CodeBlock.builder().add("$T.of(", SET);
        boolean first = true;

        for (final String joinPath: joinPaths) {

            if (!first) {

                builder.add(", ");
            }
            builder.add("$S", joinPath);
            first = false;
        }
        return builder.add(")").build();
    }

    private AnnotationSpec generatedAnnotation() {

        return AnnotationSpec.builder(Generated.class).addMember(VALUE, "$S", processorName).build();
    }
}

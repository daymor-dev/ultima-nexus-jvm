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

import javax.annotation.processing.Generated;
import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.extract.SourceEntityTypeNameResolver;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.SourceInverseRelationship;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Generates a per-entity {@code {Entity}InverseRegistry} class
 * holding a single
 * {@code public static final InverseRelationshipRegistry INSTANCE}
 * constant populated from the {@link QueryConfig#inverses()} list.
 *
 * <p>
 * The generated registry is consumed at runtime by
 * {@code FilterSpecificationBuilder} via the generated
 * repository's {@code inverseRegistry()} default override —
 * filter criteria whose first dotted-path segment names an
 * inverse relationship compile to {@code EXISTS} subqueries
 * rooted at the registered owning-side entity, correlated via
 * the owning-side relationship field.
 * </p>
 *
 * <p>
 * The class is constants-only: a private constructor (PMD
 * {@code UncommentedEmptyMethodBody}-friendly) and a single
 * {@code INSTANCE} field. When {@link QueryConfig#inverses()}
 * is empty, the field initialises to
 * {@code InverseRelationshipRegistry.empty()} so the cost of an
 * inverse-free entity is one static read of the singleton.
 * </p>
 *
 * {@snippet :
 *
 * EntityInverseRegistryGenerator gen = new EntityInverseRegistryGenerator(config, "proc.Name");
 *
 * JavaFile file = gen.generate();
 *
 * // Produces, e.g. for Project (Task.project: Project), with declared `tasks` collection:
 * // public final class ProjectInverseRegistry {
 * //
 * // public static final InverseRelationshipRegistry INSTANCE
 * // = new InverseRelationshipRegistry(Map.of("tasks",
 * // new InverseRelationshipRegistry.Registration(TaskEntity.class, "project")));
 * //
 * // private ProjectInverseRegistry() { /* Not instantiable * / }
 * // }
 * }
 *
 * @author Malcolm Rozé
 * @see    QueryConfig#inverses()
 * @see    SourceInverseRelationship
 * @since  0.9.0
 */
public final class EntityInverseRegistryGenerator {

    /** FQN of the runtime registry type the generated constant is bound to. */
    private static final ClassName INVERSE_REGISTRY = SpringClassNames.INVERSE_RELATIONSHIP_REGISTRY;

    /** FQN of the registration record nested inside the runtime registry type. */
    private static final ClassName REGISTRATION = INVERSE_REGISTRY.nestedClass("Registration");

    /** FQN of {@code java.util.Map}. */
    private static final ClassName MAP = ClassName.get(Map.class);

    /** Annotation member {@code "value"}. */
    private static final String VALUE = "value";

    /** Query configuration the registry is generated from. */
    private final QueryConfig config;

    /** Canonical processor name for {@code @Generated}. */
    private final String processorName;

    /**
     * Creates a new inverse-registry generator.
     *
     * @param queryConfig   the query configuration; must be
     *                      {@linkplain QueryConfig#enabled() enabled}.
     * @param processorName the canonical processor name written to
     *                      {@code @Generated}.
     */
    public EntityInverseRegistryGenerator(final QueryConfig queryConfig, final String processorName) {

        this.config = queryConfig;
        this.processorName = processorName;
    }

    /**
     * Generates the inverse-registry class as a {@link JavaFile}.
     *
     * @return                       the generated Java file.
     * @throws IllegalStateException if {@link QueryConfig#enabled()}
     *                               is {@code false}.
     */
    public JavaFile generate() {

        if (!config.enabled()) {

            throw new IllegalStateException(
                "QueryConfig must be enabled to generate the inverse-relationship registry");
        }
        final FieldSpec instance
            = FieldSpec.builder(INVERSE_REGISTRY, "INSTANCE", Modifier.PUBLIC, Modifier.STATIC, Modifier.FINAL)
                .initializer(buildInitializer())
                .build();

        final MethodSpec privateConstructor
            = MethodSpec.constructorBuilder().addModifiers(Modifier.PRIVATE).addCode("// Not instantiable\n").build();

        final TypeSpec type = TypeSpec.classBuilder(config.inverseRegistrySimpleName())
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(generatedAnnotation())
            .addField(instance)
            .addMethod(privateConstructor)
            .build();

        return JavaFile.builder(config.packageName(), type).indent("    ").skipJavaLangImports(true).build();
    }

    private CodeBlock buildInitializer() {

        if (config.inverses().isEmpty()) {

            return CodeBlock.of("$T.empty()", INVERSE_REGISTRY);
        }
        final CodeBlock.Builder map = CodeBlock.builder().add("new $T($T.ofEntries(", INVERSE_REGISTRY, MAP);
        boolean first = true;

        for (final SourceInverseRelationship inverse: config.inverses()) {

            if (!first) {

                map.add(", ");
            }
            map.add("$T.entry($S, new $T($T.class, $S))", MAP, inverse.inversePathName(), REGISTRATION,
                ownerEntityClass(inverse.ownerSource()), inverse.ownerFieldName());
            first = false;
        }
        return map.add("))").build();
    }

    private static ClassName ownerEntityClass(final SourceType ownerSource) {

        return SourceEntityTypeNameResolver.resolve(ownerSource);
    }

    private AnnotationSpec generatedAnnotation() {

        return AnnotationSpec.builder(Generated.class).addMember(VALUE, "$S", processorName).build();
    }
}

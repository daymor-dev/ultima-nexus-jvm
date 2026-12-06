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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.builder;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.element.GetterNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.RequiredParents;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;

/**
 * Adds to a JPA entity's test-data builder the methods that store a sample row
 * — and, for an entity with required references, the parents it hangs on.
 *
 * <p>
 * {@code stored(emf)} stores one sample row, its own required parents first,
 * and returns it; it draws a fresh index each call, so repeated parents never
 * collide on a unique field. {@code withStoredParents(emf, entity)} gives an
 * unsaved sample the parents it must reference, each stored through its own
 * builder, and leaves storing the sample itself to the caller — a repository,
 * an entity manager, or the application's own endpoint.
 * </p>
 *
 * {@snippet :
 *
 * StoredSeeds.addTo(builder, metadata, "aCarton");
 * // CartonTestDataBuilder.withStoredParents(emf, CartonTestDataBuilder.aCarton())
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class StoredSeeds {

    /** The builder's counter of stored samples. */
    private static final String STORED_FIELD = "STORED";

    /** The entity-manager factory parameter. */
    private static final String EMF = "emf";

    /** The Javadoc line documenting the entity-manager factory parameter. */
    private static final String EMF_DOC = "@param emf the application's entity-manager factory\n";

    /** The sample parameter. */
    private static final String ENTITY = "entity";

    private StoredSeeds() {

        // Not instantiable
    }

    /**
     * Adds the storing methods to the builder of an entity kept by JPA; leaves
     * any other builder untouched.
     *
     * @param builder     the test-data builder under construction.
     * @param metadata    the entity metadata.
     * @param factoryName the builder's sample factory name.
     */
    static void addTo(final TypeSpec.Builder builder, final EntityMetadata metadata, final String factoryName) {

        if (!metadata.adapterPlan().hasJpaOutput()) {

            return;
        }
        final ClassName entityType = metadata.entityTypeName();
        final List<PropertyDescriptor> parents = RequiredParents.of(metadata);

        builder.addField(
            FieldSpec.builder(AtomicInteger.class, STORED_FIELD, Modifier.PRIVATE, Modifier.STATIC, Modifier.FINAL)
                .addJavadoc("Counts the samples stored, so each one's unique fields differ.\n")
                .initializer("new $T()", AtomicInteger.class)
                .build());

        if (!parents.isEmpty()) {

            builder.addMethod(withStoredParents(entityType, parents));
        }
        builder.addMethod(stored(entityType, factoryName, !parents.isEmpty()));
    }

    private static MethodSpec withStoredParents(final ClassName entityType, final List<PropertyDescriptor> parents) {

        final MethodSpec.Builder method = MethodSpec.methodBuilder("withStoredParents")
            .addJavadoc("Returns the sample with every required parent it lacks stored and referenced.\n")
            .addJavadoc(EMF_DOC)
            .addJavadoc("@param entity the unsaved sample\n")
            .addJavadoc("@return the sample, referencing stored parents\n")
            .addModifiers(Modifier.PUBLIC, Modifier.STATIC)
            .returns(entityType)
            .addParameter(SpringTestClassNames.ENTITY_MANAGER_FACTORY, EMF, Modifier.FINAL)
            .addParameter(entityType, ENTITY, Modifier.FINAL)
            .addStatement("final $T builder = $N.toBuilder()", entityType.nestedClass("Builder"), ENTITY);

        for (final PropertyDescriptor parent: parents) {

            method
                .beginControlFlow("if ($N.$N() == null)", ENTITY,
                    GetterNames.toGetterName(parent.fieldName(), parent.type()))
                .addStatement("builder.$N($T.stored($N))", parent.fieldName(), RequiredParents.builderOf(parent), EMF)
                .endControlFlow();
        }
        return method.addStatement("return builder.build()").build();
    }

    private static MethodSpec stored(final ClassName entityType, final String factoryName, final boolean hasParents) {

        final MethodSpec.Builder method = MethodSpec.methodBuilder("stored")
            .addJavadoc("Stores a new sample, its required parents first, and returns it.\n")
            .addJavadoc(EMF_DOC)
            .addJavadoc("@return the stored sample\n")
            .addModifiers(Modifier.PUBLIC, Modifier.STATIC)
            .returns(entityType)
            .addParameter(SpringTestClassNames.ENTITY_MANAGER_FACTORY, EMF, Modifier.FINAL);

        if (hasParents) {

            method.addStatement("final $T sample = withStoredParents($N, $N($N.getAndIncrement()))", entityType, EMF,
                factoryName, STORED_FIELD);
        } else {

            method.addStatement("final $T sample = $N($N.getAndIncrement())", entityType, factoryName, STORED_FIELD);
        }
        return method
            .beginControlFlow("try ($T em = $N.createEntityManager())", SpringTestClassNames.ENTITY_MANAGER, EMF)
            .addStatement("em.getTransaction().begin()")
            .addStatement("em.persist(sample)")
            .addStatement("em.getTransaction().commit()")
            .endControlFlow()
            .addStatement("return sample")
            .build();
    }
}

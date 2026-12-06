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

package dev.daymor.ultimanexus.jvm.processor.java.dto;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

/**
 * How a generated mapper publishes the optimistic-lock version of a row.
 *
 * <p>
 * The domain type has no version; only the entity does. The entity mapper therefore records the entity's version
 * against each domain instance it builds, in the {@code VersionLedger}, and the response mapper fills the response's
 * {@code version} component from the ledger for the very instance it is mapping. A list page and a single row publish
 * it the same way.
 * </p>
 *
 * {@snippet :
 * new MapperInterfaceGenerator(pkg, name, domain, specs, processor)
 *     .publishingVersions(new VersionPublishing(List.of(responseType), null));
 * }
 *
 * @param  responses    the response types whose {@code version} component the forward mapping fills.
 * @param  recordedFrom the entity whose {@code getVersion()} is recorded, or {@code null} to record nothing.
 * @param  nested       the related versioned entities the mapper carries nested inside its own type.
 * @author              Malcolm Rozé
 * @since               0.9.0
 */
public record VersionPublishing(
    List<? extends TypeName> responses, @Nullable TypeName recordedFrom, List<NestedVersionedReference> nested) {

    /** Publishes nothing. */
    public static final VersionPublishing NONE = new VersionPublishing(List.of(), null, List.of());

    /** The ledger the version is recorded in. */
    private static final ClassName LEDGER
        = ClassName.get("dev.daymor.ultimanexus.jvm.application.contract.readable", "VersionLedger");

    /** The mapping target: the parameter of the callback and the member naming the property. */
    private static final String TARGET = "target";

    /** The mapping source parameter. */
    private static final String SOURCE = "source";

    /**
     * Creates the specification of a mapper that carries no related versioned entity.
     *
     * @param responses    the response types that carry a {@code version} component.
     * @param recordedFrom the entity whose version is recorded, or {@code null}.
     */
    public VersionPublishing(final List<? extends TypeName> responses, @Nullable final TypeName recordedFrom) {

        this(responses, recordedFrom, List.of());
    }

    /**
     * Creates the specification.
     *
     * @param responses    the response types that carry a {@code version} component.
     * @param recordedFrom the entity whose version is recorded, or {@code null}.
     * @param nested       the related versioned entities carried nested, in order and without duplicates.
     */
    public VersionPublishing {

        responses = List.copyOf(responses);
        nested = List.copyOf(new LinkedHashSet<>(nested));
    }

    /**
     * Returns the conversions of the related versioned entities the mapper carries nested.
     *
     * @return one abstract method per distinct nested reference.
     */
    List<MethodSpec> nestedReferences() {

        return nested.stream().map(NestedVersionedReference::method).toList();
    }

    /**
     * Returns the MapStruct expression reading the version of the mapped instance from the ledger.
     *
     * @return the expression.
     */
    static String ledgerLookup() {

        return "java(" + LEDGER.canonicalName() + ".versionOf(" + SOURCE + "))";
    }

    /**
     * Adds the version mapping to the forward method when its counterpart publishes it.
     *
     * @param  forward     the forward mapping method.
     * @param  counterpart the type the method maps to.
     * @return             the method, with the version filled from the ledger when the counterpart publishes it.
     */
    MethodSpec expose(final MethodSpec forward, final TypeName counterpart) {

        if (!responses.contains(counterpart)) {

            return forward;
        }
        return forward.toBuilder()
            .addAnnotation(AnnotationSpec.builder(DtoClassNames.MAPPING)
                .addMember(TARGET, "$S", "version")
                .addMember("expression", "$S", ledgerLookup())
                .build())
            .build();
    }

    /**
     * Returns the callback that records the entity's version against the domain instance just built.
     *
     * @param  domainType the domain type the mapper builds.
     * @return            the callback, or empty when nothing is recorded.
     */
    Optional<MethodSpec> recorder(final TypeName domainType) {

        if (recordedFrom == null) {

            return Optional.empty();
        }
        return Optional.of(recorder("recordVersion", recordedFrom, domainType));
    }

    /**
     * Returns a callback that records the version of the entity read against the model instance built from it.
     *
     * @param  name   the callback name.
     * @param  entity the entity type, which has {@code getVersion()}.
     * @param  model  the model type the mapper builds.
     * @return        the callback.
     */
    static MethodSpec recorder(final String name, final TypeName entity, final TypeName model) {

        return MethodSpec.methodBuilder(name)
            .addAnnotation(DtoClassNames.AFTER_MAPPING)
            .addModifiers(Modifier.PUBLIC, Modifier.DEFAULT)
            .addParameter(entity, SOURCE)
            .addParameter(ParameterSpec.builder(model, TARGET).addAnnotation(DtoClassNames.MAPPING_TARGET).build())
            .addStatement("$T.record($N, $N.getVersion())", LEDGER, TARGET, SOURCE)
            .build();
    }
}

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

package dev.daymor.ultimanexus.jvm.processor.common;

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.common.element.GetterNames;

/**
 * Helper that classifies the application-layer domain type of an
 * {@link EntityMetadata} as either record-shaped or bean-shaped.
 *
 * <p>
 * Code generators that read from a domain instance need this signal
 * to pick the right accessor: bare component {@code x()} for record
 * domains, bean-style {@code getX()} / {@code isX()} otherwise. See
 * {@link GetterNames#toAccessorName}.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class DomainShape {

    private DomainShape() {

        // Not instantiable
    }

    /**
     * Returns the {@link GetterNames.OwnerShape} of the metadata's
     * domain type. The domain is record-shaped when the user's
     * source is a {@code RECORD}, the topology is non-SAME, and the
     * resolved domain {@link ClassName} is the user's source type
     * itself (i.e. the framework did NOT generate a standalone
     * {@code *Model} adapter class).
     *
     * @param  metadata the entity metadata
     * @return          the domain owner shape — never {@code null}
     */
    public static GetterNames.OwnerShape of(final EntityMetadata metadata) {

        final DtoTypology typology = metadata.naming().dtoTypology();
        final ClassName domain = typology.domainType();

        // Compared against the SOURCE type, not the generated entity: the domain resolves to the
        // user's record, which lives in the package the record was declared in, while
        // metadata.packageName() is where the generated entity is emitted. Those differ whenever an
        // entity sub-package is configured, and comparing against the latter answered BEAN for a
        // record domain — emitting getX() accessors a record does not have.
        if (metadata.adapterPlan().carriesGeneratedEntityEndToEnd()
            || metadata.sourceKind() != SourceKind.RECORD
            || typology.isSame()
            || domain == null
            || !domain.equals(metadata.sourceTypeName())) {

            return GetterNames.OwnerShape.BEAN;
        }
        return GetterNames.OwnerShape.RECORD;
    }
}

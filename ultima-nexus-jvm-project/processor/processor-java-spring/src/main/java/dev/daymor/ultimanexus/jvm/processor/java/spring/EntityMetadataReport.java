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

package dev.daymor.ultimanexus.jvm.processor.java.spring;

import java.util.List;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;

/**
 * Renders what the framework read from an entity declaration, one line per facet, so a build can print it and a test
 * can compare the same declaration read through different front ends.
 *
 * <p>
 * The report is switched on with the compiler option {@code -Aultimanexus.metadata.report=true} (a KSP option of the
 * same
 * name for Kotlin) and is emitted as one note per entity. It leaves out what legitimately differs between front ends
 * for
 * one declaration: the generated names that depend on where the declaration lives (the source type's nesting, the REST
 * path and the table name).
 * </p>
 *
 * {@snippet :
 *
 * // -Aultimanexus.metadata.report=true
 * // note: ultimanexus metadata of Voucher:
 * // id: IdTypeInfo[idType=java.util.UUID, ...]
 * // properties: PropertyCatalog[...]
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class EntityMetadataReport {

    /** The processor option that switches the report on. */
    public static final String OPTION = "ultimanexus.metadata.report";

    /** The first line of a report, followed by the entity's simple name. */
    public static final String HEADING = "ultimanexus metadata of ";

    private EntityMetadataReport() {

        // Not instantiable
    }

    /**
     * Renders the facets of one entity that do not depend on where its declaration lives.
     *
     * @param  metadata the resolved metadata.
     * @return          one {@code facet: value} line per facet.
     */
    public static List<String> facets(final EntityMetadata metadata) {

        return List.of("id: " + metadata.idTypeInfo(), "typology: " + metadata.naming().dtoTypology(),
            "properties: " + metadata.propertyCatalog(), "operations: " + metadata.api().operations(),
            "patch: " + metadata.api().patch(), "apiMeta: " + metadata.api().apiMeta(),
            "rateLimit: " + metadata.api().rateLimit(), "featureFlag: " + metadata.api().featureFlag(),
            "sourceKind: " + metadata.persistence().sourceKind(), "flags: " + metadata.persistence().flags(),
            "inheritance: " + metadata.persistence().inheritance(), "config: " + metadata.persistence().config(),
            "hierarchy: " + metadata.typeHierarchy(), "dto: " + metadata.dtoContext(),
            "adapters: " + metadata.adapterPlan(), "businessKey: " + metadata.businessKey(),
            "actions: " + metadata.actions(), "stateMachine: " + metadata.stateMachine());
    }

    /**
     * Renders the whole report of one entity.
     *
     * @param  metadata the resolved metadata.
     * @return          the heading and one indented line per facet.
     */
    public static String render(final EntityMetadata metadata) {

        final StringBuilder report = new StringBuilder(HEADING).append(metadata.entitySimpleName()).append(':');

        for (final String facet: facets(metadata)) {

            report.append("\n  ").append(facet);
        }
        return report.toString();
    }
}

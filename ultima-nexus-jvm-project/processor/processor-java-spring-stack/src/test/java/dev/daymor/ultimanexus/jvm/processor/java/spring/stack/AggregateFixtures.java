/*
 * Copyright (C) 2026 daymor.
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

import java.util.List;
import java.util.Set;

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.common.BusinessKeyField;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryableProperty;

/**
 * The entity the aggregate-operation tests generate for: a play event that lets a request total when it was played
 * and group by the track, filtered by the track.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class AggregateFixtures {

    /** The fixture entity's package. */
    static final String PACKAGE = "com.example.history";

    /** The fixture entity's simple name. */
    static final String ENTITY = "Play";

    /** The route and service of the fixture entity. */
    static final String PLAYS = "plays";

    /** The aggregable field. */
    static final String PLAYED_AT = "playedAt";

    /** The groupable and filterable field. */
    static final String TRACK = "track";

    private AggregateFixtures() {

        // Not instantiable
    }

    /**
     * The fixture entity, serving only the paged list and the aggregate so the generated client stays short.
     *
     * @return the entity.
     */
    static EntityMetadata play() {

        return play(CrudOperationSet.of("FIND_ALL", "AGGREGATE"));
    }

    /**
     * The fixture entity with the given operations.
     *
     * @param  operations the operations the entity serves.
     * @return            the entity.
     */
    static EntityMetadata play(final CrudOperationSet operations) {

        return play(operations, BusinessKeyField.NONE);
    }

    /**
     * Builds the fixture entity with a business key.
     *
     * @param  operations the operations the entity exposes.
     * @param  key        the business key the entity declares.
     * @return            the fixture metadata.
     */
    static EntityMetadata play(final CrudOperationSet operations, final BusinessKeyField key) {

        final ClassName uuid = ClassName.get("java.util", "UUID");

        return EntityMetadata.builder()
            .naming(PACKAGE, ENTITY, ClassName.get(PACKAGE, ENTITY), ClassName.get(PACKAGE, "PlayEntity"))
            .idTypeInfo(uuid, uuid)
            .propertyCatalog(
                List.of(
                    new PropertyDescriptor(TRACK, ClassName.get(String.class), List.of(), false, false, false, null),
                    new PropertyDescriptor(PLAYED_AT, ClassName.get(Long.class), List.of(), false, false, false, null)),
                List.of())
            .api(operations, "/" + PLAYS)
            .persistence("play", SourceKind.RECORD, PersistenceFlags.NONE, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .businessKey(key)
            .build();
    }

    /**
     * The query configuration of {@code @Queryable(filterable = true, aggregate = true)} with {@code playedAt}
     * aggregable, {@code track} groupable and filterable by equality.
     *
     * @return the configuration.
     */
    static QueryConfig aggregated() {

        return aggregated(Set.of(PLAYED_AT), Set.of(TRACK));
    }

    /**
     * The aggregate query configuration with the given allowlists.
     *
     * @param  aggregable the fields a projection may total.
     * @param  groupable  the fields a request may group by.
     * @return            the configuration.
     */
    static QueryConfig aggregated(final Set<String> aggregable, final Set<String> groupable) {

        return new QueryConfig(PACKAGE, ENTITY,
            List.of(new QueryableProperty(TRACK, ClassName.get(String.class), false, Set.of("EQ"))), List.of(),
            List.of(), true, false, true, aggregable, groupable, false, false, false);
    }
}

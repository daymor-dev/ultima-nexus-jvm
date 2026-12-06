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

import java.util.EnumSet;
import java.util.List;

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.DtoTypology;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.InverseReads;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipCodegen;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipKind;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipMapping;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipPersistence;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.TargetAccess;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;

/**
 * The entity fixtures the collection-write suites share: a {@code Playlist} owning a collection of {@code Track}s,
 * varying in how the collection is stored, whether it is patchable and whether its members belong to a tenant.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class CollectionAdapterFixtures {

    /** Canonical processor name written to {@code @Generated}. */
    static final String PROCESSOR_NAME = "test.Processor";

    /** Source package of the entities. */
    private static final String PACKAGE_NAME = "com.example";

    /** Source simple name of the owning entity. */
    private static final String ENTITY_NAME = "Playlist";

    /** The name of the collection property the tracks point back through. */
    private static final String INVERSE_FIELD = "playlist";

    /** The name of the collection property. */
    private static final String TRACKS = "tracks";

    /** The UUID id type. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    private CollectionAdapterFixtures() {

        // Not instantiable
    }

    /**
     * Builds the metadata of a playlist owning a collection of tracks.
     *
     * @param  store          the output adapter storing the entity.
     * @param  kind           how the collection is related: many-to-many or one-to-many.
     * @param  patchable      whether the collection is declared patchable.
     * @param  tenantScoped   whether the tracks belong to a tenant.
     * @param  distinctDomain whether the application declares a domain model apart from the entity.
     * @return                the entity metadata.
     */
    static EntityMetadata playlist(
        final OutputAdapterKind store, final RelationshipDescriptor.Type kind, final boolean patchable,
        final boolean tenantScoped, final boolean distinctDomain) {

        return playlist(store, kind, patchable, tenantScoped, distinctDomain, false);
    }

    /**
     * Builds the metadata of a playlist owning a collection of tracks, which may be the inverse side of the tracks'
     * own reference to it.
     *
     * @param  store          the output adapter storing the entity.
     * @param  kind           how the collection is related: many-to-many or one-to-many.
     * @param  patchable      whether the collection is declared patchable.
     * @param  tenantScoped   whether the tracks belong to a tenant.
     * @param  distinctDomain whether the application declares a domain model apart from the entity.
     * @param  inverse        whether the collection is mapped by the tracks' reference to the playlist.
     * @return                the entity metadata.
     */
    static EntityMetadata playlist(
        final OutputAdapterKind store, final RelationshipDescriptor.Type kind, final boolean patchable,
        final boolean tenantScoped, final boolean distinctDomain, final boolean inverse) {

        final String mappedBy;

        if (inverse) {

            mappedBy = INVERSE_FIELD;
        } else {

            mappedBy = "";
        }

        final ClassName track = ClassName.get(PACKAGE_NAME, "Track");
        final RelationshipDescriptor relationship = new RelationshipDescriptor(
            new RelationshipKind(kind, ClassName.get(PACKAGE_NAME, "TrackEntity"), track, null, null, InverseReads.NONE,
                "/tracks"),
            new RelationshipMapping(inverse, mappedBy, INVERSE_FIELD, false, false, List.of()),
            new RelationshipPersistence(false, List.of(), "", false),
            new RelationshipCodegen(false, false, false, false, false, patchable, true))
            .withTargetAccess(TargetAccess.NONE.withTenantScoped(tenantScoped));
        final PropertyDescriptor tracks
            = new PropertyDescriptor(TRACKS, track, List.of(), false, false, false, relationship);
        final DtoTypology typology;

        if (distinctDomain) {

            typology = DtoTypology.single(ClassName.get(PACKAGE_NAME, "PlaylistDto"),
                ClassName.get(PACKAGE_NAME, ENTITY_NAME), ClassName.get(PACKAGE_NAME, "PlaylistDtoMapper"),
                ClassName.get(PACKAGE_NAME, "PlaylistEntityMapper"));
        } else {

            typology = DtoTypology.SAME;
        }
        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, "PlaylistEntity"), typology)
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.of(tracks), List.of())
            .api(CrudOperationSet.all(), "/playlists")
            .persistence(INVERSE_FIELD, SourceKind.RECORD, PersistenceFlags.NONE,
                new InheritanceInfo("NONE", "dtype", ""), PersistenceConfig.EMPTY)
            .adapterPlan(new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(store),
                EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null))
            .build();
    }
}

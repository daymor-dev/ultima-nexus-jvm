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

import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.FieldConstraints;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FieldLink;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FieldListing;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FieldPresentation;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FieldSurface;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FrontendFieldModel;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for a Compose form field shown only once the relationship it depends on is chosen.
 *
 * <p>
 * A track's number is a position within its album, so the form does not ask for it before an album is chosen. The
 * screen, the form state and the state holder each carry part of that rule, and a part missing from any one of them
 * shows as a field that appears too early, a form held back by a field nobody can see, or a number sent under no
 * album — so each is asserted where it is emitted.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ComposeConditionalFieldTest {

    /** The fixture entity's package. */
    private static final String PACKAGE_NAME = "com.example.music";

    /** The fixture entity's REST path. */
    private static final String PATH = "/tracks";

    /** The fixture entity's simple name. */
    private static final String ENTITY = "Track";

    /** The relationship the conditional field is shown with. */
    private static final String ALBUM = "album";

    /** The related entity's simple name. */
    private static final String ALBUM_TYPE = "Album";

    /** The id type of the fixture entity. */
    private static final ClassName UUID_TYPE = ClassName.get(UUID.class);

    @Test
    void shouldDrawTheFieldOnlyOnceTheAlbumIsChosen() {

        final String screens = new ComposeScreenGenerator(metadata(), view(), StoreFileConfigs.none()).generate();

        assertThat(screens).contains("if (form.album.isNotBlank()) {")
            .contains("val albumChosen = albumOptions.options");
    }

    @Test
    void shouldNameTheChosenAlbumInTheFieldsLabel() {

        final String screens = new ComposeScreenGenerator(metadata(), view(), StoreFileConfigs.none()).generate();

        assertThat(screens).contains("uiText(\"ultima-nexus.field.track.tracknumber.context\", \"Position in {0}\")"
            + ".replace(\"{0}\", albumChosen)");
    }

    @Test
    void shouldCheckAndSendTheFieldOnlyWhileItIsShown() {

        final String state = new ComposeFormStateGenerator(metadata(), view()).generate();

        assertThat(state).contains("if (album.isNotBlank() && ")
            .contains("public val trackNumberValue: Int? get() = if (album.isBlank()) null else ");
    }

    @Test
    void shouldClearTheFieldWhenTheAlbumIsCleared() {

        final String holder = new ComposeStateGenerator(metadata(), view(), StoreFileConfigs.none()).generate();

        assertThat(holder)
            .contains("it.form.copy(album = value, trackNumber = if (value.isBlank()) \"\" else it.form.trackNumber)");
    }

    private static FrontendViewModel view() {

        return FrontendViewModel.of(PATH, List.of(albumField(), trackNumberField()), false,
            Set.of(FrontendViewModel.COMPOSE), false);
    }

    private static FrontendFieldModel albumField() {

        return new FrontendFieldModel(ALBUM, ALBUM_TYPE, ClassName.get(PACKAGE_NAME, ALBUM_TYPE), false, true, false,
            new FieldSurface(FieldListing.NONE, FieldConstraints.none(),
                new FieldLink(FieldLink.LinkKind.TO_ONE, ALBUM_TYPE, "albums")));
    }

    private static FrontendFieldModel trackNumberField() {

        return new FrontendFieldModel("trackNumber", "Track Number", ClassName.get(Integer.class), false, true, false,
            new FieldSurface(FieldListing.NONE, FieldConstraints.none(), FieldLink.NONE,
                new FieldPresentation(ALBUM, "", "Position in {0}")));
    }

    private static EntityMetadata metadata() {

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY, ClassName.get(PACKAGE_NAME, ENTITY),
                ClassName.get(PACKAGE_NAME, "TrackEntity"))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.<PropertyDescriptor>of(), List.of())
            .api(CrudOperationSet.all(), PATH)
            .persistence("track", SourceKind.RECORD, PersistenceFlags.NONE, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .build();
    }
}

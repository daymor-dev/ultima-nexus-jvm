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

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.adapter.FieldLink;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FieldSurface;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FrontendFieldModel;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the selection of fields a multiplatform screen may read from the response model.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ComposeResponseFieldsTest {

    /** The name of the to-many field. */
    private static final String BADGES = "badges";

    /** The type every field of the fixture holds. */
    private static final ClassName TYPE = ClassName.get("java.lang", "String");

    @Test
    void shouldDropToManyRelationshipBecauseTheResponseModelHasNoMemberForIt() {

        final FrontendFieldModel name
            = new FrontendFieldModel("name", "Name", TYPE, false, true, true, FieldSurface.NONE);
        final FrontendFieldModel badges = new FrontendFieldModel(BADGES, "Badges", TYPE, false, false, false,
            new FieldSurface(FieldSurface.NONE.listing(), FieldSurface.NONE.constraints(),
                new FieldLink(FieldLink.LinkKind.TO_MANY, "Badge", BADGES), FieldSurface.NONE.presentation()));

        final List<FrontendFieldModel> readable = ComposeResponseFields.readable(List.of(name, badges));

        assertThat(readable).containsExactly(name);
    }
}

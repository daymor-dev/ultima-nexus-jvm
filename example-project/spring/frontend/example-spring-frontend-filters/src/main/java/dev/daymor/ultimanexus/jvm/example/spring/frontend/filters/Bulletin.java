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

package dev.daymor.ultimanexus.jvm.example.spring.frontend.filters;

import java.util.Set;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Filter;
import dev.daymor.ultimanexus.jvm.annotation.GenerateFrontend;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.ListView;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.Relationship;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipFeature;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipType;
import dev.daymor.ultimanexus.jvm.annotation.UiField;

/**
 * A bulletin whose generated lists offer a filter control.
 *
 * <p>
 * {@link ListView#filterable()} names the urgency and the topics. The Vaadin and htmx lists draw a Filters button
 * counting the chosen values, the chosen values as removable chips above the rows, and the choices themselves — the
 * urgency's constants, and every topic by its name, as {@link UiField#optionLabel()} names it. A row matches any of
 * the values chosen in a filter, and every filter at once; the selection travels to the server as the
 * {@code urgencyIn} and {@code topicsIdIn} parameters of the bulletin's own filter request.
 * </p>
 *
 * {@snippet :
 *
 * Bulletin storm = new Bulletin(null, "Storm warning", Urgency.FLASH, Set.of());
 * }
 *
 * @param  id       The unique identifier.
 * @param  headline What the bulletin says, in a line.
 * @param  urgency  How soon it needs reading.
 * @param  topics   What it is about, linked one topic at a time through the link endpoint.
 * @author          Malcolm Rozé
 * @since           0.9.0
 */
@GenerateStack
@GenerateFrontend
@GenerateTests
@Queryable(filterable = true)
@ListView(columns = {
    "headline", Bulletin.URGENCY
}, filterable = {
    Bulletin.URGENCY, "topics"
})
public record Bulletin(
    @Nullable UUID id, @NotBlank String headline, @Nullable Urgency urgency, @UiField(optionLabel = "name")
    @Filter(traversable = true) @Relationship(type = RelationshipType.MANY_TO_MANY, generate = {
        RelationshipFeature.LINK, RelationshipFeature.FIND, RelationshipFeature.COUNT
    }) @Nullable Set<Topic> topics){

    /** Named as a column and as a filter. */
    static final String URGENCY = "urgency";
}

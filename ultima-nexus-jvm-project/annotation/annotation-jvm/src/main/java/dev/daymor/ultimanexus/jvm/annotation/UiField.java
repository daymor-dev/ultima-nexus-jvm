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

package dev.daymor.ultimanexus.jvm.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Shapes how one field of an entity's generated frontend is presented.
 *
 * <p>
 * The field-level peer of {@link ListView} and {@link DetailView}: every renderer reads the same declaration.
 * </p>
 * <ul>
 * <li>{@link #label()} replaces the label derived from the property name.</li>
 * <li>{@link #shownWith()} makes a field whose meaning depends on a to-one relationship appear only once that
 * relationship is chosen. A track's number is a position within its album: asked for before an album is chosen, it
 * is a number with no referent. The field is hidden until the relationship has a value, and cleared when it loses
 * one. Its label may name the chosen row with {@code {0}} — "Position in {0}" — which only the form uses: a list
 * column or a detail row has no single chosen row to name, and keeps the label derived from the property name.</li>
 * <li>{@link #optionLabel()} names, on a relationship field, the property of the related entity that names one of
 * its rows — what a picker lists and a list filter shows as a chip, instead of the row's identifier. A web picker
 * searches the rows by what is typed in that property when the related entity can filter by it
 * ({@code @Queryable(filterable = true)}).</li>
 * </ul>
 *
 * {@snippet :
 * @GenerateStack
 * @GenerateFrontend
 * @ListView(filterable = "tags")
 * public record Track(
 *     @Nullable UUID id, String title,
 *     @UiField(optionLabel = "title") @Relationship(type = RelationshipType.MANY_TO_ONE) @Nullable Album album,
 *     @UiField(shownWith = "album", label = "Position in {0}") @Nullable Integer trackNumber,
 *     @UiField(optionLabel = "name") @Filter(traversable = true)
 *     @Relationship(type = RelationshipType.MANY_TO_MANY) Set<Tag> tags) {}
 * }
 *
 * <p>
 * A field shown with a relationship is empty until that relationship is chosen, so it cannot also be required.
 * Naming a field that is not an editable to-one relationship in {@link #shownWith()}, using {@code {0}} without it,
 * or setting
 * {@link #optionLabel()} on a field that is not a relationship is a compile error.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    GenerateFrontend
 * @see    ListView
 * @since  0.9.0
 */
@Target({
    ElementType.FIELD, ElementType.RECORD_COMPONENT
})
@Retention(RetentionPolicy.CLASS)
public @interface UiField {

    /**
     * The label shown for the field. Defaults to an empty string, which derives the label from the property name.
     * With {@link #shownWith()}, {@code {0}} is replaced by the chosen related row's label; such a label heads the
     * form's input only.
     *
     * @return the label, or an empty string for the derived one.
     */
    String label() default "";

    /**
     * The to-one relationship of the same entity the field is shown with. Defaults to an empty string, which shows
     * the field unconditionally.
     *
     * @return the relationship's field name, or an empty string.
     */
    String shownWith() default "";

    /**
     * On a relationship field, the property of the related entity that names one of its rows. Defaults to an empty
     * string, which shows the row's identifier.
     *
     * @return the related entity's property name, or an empty string.
     */
    String optionLabel() default "";
}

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

package dev.daymor.ultimanexus.jvm.processor.common.adapter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import com.squareup.javapoet.ClassName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FrontendFieldModel;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;

/**
 * What an entity's {@code @OwnedBy} declaration changes on a generated
 * server-rendered view, resolved once for every emitter that renders or tests one.
 *
 * <p>
 * The owner is never a form input: the server decides it. So the views drop the
 * owner field from the form, gate each row's write actions on the owner, and — for
 * a viewer holding a shared role — offer a choice between their own row and a
 * shared one. The generated view and the generated functional test both read this,
 * so the form the test submits is the form the view renders.
 * </p>
 *
 * <p>
 * {@link #tracksSubject()} holds only when the owner is a plain text property the
 * server fills with the principal's name; any other owner can not be compared with
 * the viewer, so its rows keep their actions and no sharing choice is offered.
 * {@link #sharedRoles()} is empty when shared rows are not readable, because the
 * server then grants no shared write to anybody.
 * </p>
 *
 * {@snippet :
 *
 * FrontendOwnershipModel ownership = FrontendOwnershipModel.of(metadata);
 *
 * List<FrontendFieldModel> inputs = ownership.inputFields(view.fields());
 * }
 *
 * @param  owned         whether the entity declares row ownership.
 * @param  ownerField    the owning property's name, empty when not owned.
 * @param  tracksSubject whether a row's owner can be compared with the viewer's subject.
 * @param  sharedRoles   the roles the server lets write a shared row, in declaration order.
 * @author               Malcolm Rozé
 * @since                0.9.0
 */
public record FrontendOwnershipModel(
    boolean owned, String ownerField, boolean tracksSubject, List<String> sharedRoles) {

    /** The model of an entity declaring no ownership. */
    private static final FrontendOwnershipModel NOT_OWNED = new FrontendOwnershipModel(false, "", false, List.of());

    /**
     * Canonical constructor copying the shared roles in their declared order.
     *
     * @param owned         whether the entity declares row ownership.
     * @param ownerField    the owning property's name.
     * @param tracksSubject whether a row's owner can be compared with the viewer's subject.
     * @param sharedRoles   the roles the server lets write a shared row.
     */
    public FrontendOwnershipModel {

        Objects.requireNonNull(ownerField, "ownerField");
        sharedRoles = Collections.unmodifiableList(new ArrayList<>(sharedRoles));
    }

    /**
     * Resolves the model for an entity.
     *
     * @param  metadata the entity.
     * @return          the model, not owned when the entity declares no {@code @OwnedBy}.
     */
    public static FrontendOwnershipModel of(final EntityMetadata metadata) {

        if (!metadata.owned()) {

            return NOT_OWNED;
        }
        final OwnershipConfig ownership = metadata.ownership();
        final String owner = ownership.ownerProperty();
        final boolean tracksSubject
            = !ownership.reachesThroughRelationship() && !metadata.ownerIsRelationship() && isText(metadata, owner);
        return new FrontendOwnershipModel(true, owner, tracksSubject, sharedWriters(ownership));
    }

    /**
     * Whether the field is the owner, which a form never offers as an input.
     *
     * @param  field the form field.
     * @return       {@code true} for the owning property of an owned entity.
     */
    public boolean isOwnerField(final FrontendFieldModel field) {

        return owned && field.name().equals(ownerField);
    }

    /**
     * The fields a form renders as inputs: every given field but the owner.
     *
     * @param  fields the view's form fields, in order.
     * @return        the fields without the owner, in the same order.
     */
    public List<FrontendFieldModel> inputFields(final List<FrontendFieldModel> fields) {

        final List<FrontendFieldModel> inputs = new ArrayList<>(fields.size());

        for (final FrontendFieldModel field: fields) {

            if (!isOwnerField(field)) {

                inputs.add(field);
            }
        }
        return Collections.unmodifiableList(inputs);
    }

    /**
     * The owner field the form's writes carry, taken out of the inputs.
     *
     * <p>
     * A write assembles the whole row, so an owner the form simply dropped would be
     * written as absent — which a shared-role holder's update reads as "shared".
     * The view therefore still writes the owner, decided rather than typed, whether
     * or not the field was editable.
     * </p>
     *
     * @param  fields the view's form fields.
     * @return        the owner field, or {@code null} when the form holds none.
     */
    public @Nullable FrontendFieldModel carriedOwner(final List<FrontendFieldModel> fields) {

        for (final FrontendFieldModel field: fields) {

            if (isOwnerField(field)) {

                return field;
            }
        }
        return null;
    }

    // The server grants a shared write to nobody when shared rows are unreadable, so a view offering
    // "Everyone" there would have the row silently stored as the viewer's own.
    private static List<String> sharedWriters(final OwnershipConfig ownership) {

        if (ownership.sharedReadable()) {

            return ownership.sharedRoles();
        }
        return List.of();
    }

    private static boolean isText(final EntityMetadata metadata, final String owner) {

        for (final PropertyDescriptor property: metadata.properties()) {

            if (property.fieldName().equals(owner)) {

                return ClassName.get(String.class).equals(property.type());
            }
        }
        return false;
    }
}

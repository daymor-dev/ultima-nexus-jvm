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

package dev.daymor.ultimanexus.jvm.example.spring.crud.customized;

import java.io.Serial;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.Id;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Strongly-typed identifier driven through the full CRUD stack under
 * the default {@code SPLIT} DTO topology.
 *
 * <p>
 * With no {@code @GenerateDto} a {@code @GenerateStack} entity defaults
 * to {@code SPLIT}: the framework emits a {@code ApiKeyRequest} /
 * {@code ApiKeyResponse} / {@code ApiKeyPatchRequest} trio while this
 * record is the domain model. Because the wire DTOs carry the flat
 * user-facing id, the generated {@code ApiKeyEntityMapper} bridges the
 * flat {@code UUID} to the {@code @EmbeddedId ApiKeyIdEmbeddable} the
 * entity and repository use — so the REST surface is the flat
 * {@code "id": "<uuid>"}, while persistence stays strongly typed.
 * </p>
 *
 * <p>
 * {@code SPLIT} + {@code UPDATE_BY_ID} requires a {@code toBuilder()}
 * so the generated input adapter can inject the URL-path id onto the
 * mapped domain via {@code toBuilder().id(id).build()}. A record source
 * cannot use Lombok {@code @Builder}, so a hand-written builder mirrors
 * that shape — this is why the showcase lives in the customized example
 * rather than the pure-annotation example.
 * </p>
 *
 * {@snippet :
 *
 * ApiKey apiKey = ApiKey.builder().value("abc123").build();
 * }
 *
 * @param  id    the strongly-typed identifier (client-supplied)
 * @param  value the apiKey value
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
@GenerateStack(operations = {
    CrudOperation.SAVE, CrudOperation.FIND_BY_ID, CrudOperation.UPDATE_BY_ID, CrudOperation.DELETE_BY_ID
})
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
@Id(stronglyTyped = true)
public record ApiKey(@Nullable UUID id, @NotBlank String value) implements Identifiable<UUID> {

    /** Serialization identifier. */
    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Returns a new builder seeded with no component values.
     *
     * @return a fresh builder
     */
    public static Builder builder() {

        return new Builder();
    }

    @Override
    @Nullable
    public UUID getId() {

        return id;
    }

    /**
     * Returns a new builder seeded with this apiKey's current component
     * values. Required by the generated input adapter when
     * {@code UPDATE_BY_ID} is enabled — it injects the URL-path id onto
     * the mapped domain via {@code toBuilder().id(id).build()}.
     *
     * @return a pre-populated builder
     */
    public Builder toBuilder() {

        return new Builder().id(id).value(value);
    }

    /**
     * Hand-written mutable builder for {@link ApiKey}. Mirrors the Lombok
     * {@code @Builder(toBuilder = true)} shape so the framework's
     * id-injection path on {@code UPDATE_BY_ID} works without requiring
     * Lombok on a record source. Fluent setter names intentionally match
     * component names — the canonical builder idiom.
     */
    @SuppressWarnings("PMD.AvoidFieldNameMatchingMethodName")
    public static final class Builder {

        /** The id to assign on {@link #build()}. */
        private @Nullable UUID id;

        /** The value to assign on {@link #build()}. */
        private @Nullable String value;

        /**
         * Sets the id component.
         *
         * @param  newId the new id, may be {@code null}
         * @return       this builder, for chaining
         */
        public Builder id(@Nullable final UUID newId) {

            this.id = newId;
            return this;
        }

        /**
         * Sets the value component.
         *
         * @param  newValue the new value, may be {@code null}
         * @return          this builder, for chaining
         */
        public Builder value(@Nullable final String newValue) {

            this.value = newValue;
            return this;
        }

        /**
         * Builds a new {@link ApiKey} from the current builder state.
         *
         * @return a new {@link ApiKey} instance
         */
        public ApiKey build() {

            return new ApiKey(id, value);
        }
    }
}

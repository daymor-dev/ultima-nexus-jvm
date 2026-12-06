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

package dev.daymor.ultimanexus.jvm.example.spring.crud.annotation;

import java.io.Serial;
import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import lombok.Builder;
import lombok.Getter;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.DtoField;
import dev.daymor.ultimanexus.jvm.annotation.GenerateFrontend;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.MergeNullSemantic;
import dev.daymor.ultimanexus.jvm.annotation.Patch;
import dev.daymor.ultimanexus.jvm.annotation.PatchStrategy;
import dev.daymor.ultimanexus.jvm.annotation.Persistence;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Blog post showcasing the default {@code SPLIT} DTO topology:
 * a bare {@code @GenerateStack} (no {@code @GenerateDto}) splits the
 * wire shape into a {@code BlogPostRequest} (the writable fields),
 * a {@code BlogPostResponse} (every field, including the
 * server-owned {@code computedTotal}), and a
 * {@code BlogPostPatchRequest} backing the {@code MERGE_DTO}
 * strategy.
 *
 * <p>
 * The {@code computedTotal} field is marked
 * {@link DtoField#readOnly()}, so it appears only on the response
 * and is rejected if a client tries to send it. It is populated
 * server-side by {@link BlogPostTotalListener} on insert and update.
 * Because the entity carries {@code @Patch} with
 * {@link PatchStrategy#MERGE_DTO}, the domain type is a Lombok
 * {@code @Builder(toBuilder = true)} so the generated patch applier
 * can rebuild it.
 * </p>
 *
 * {@snippet :
 *
 * BlogPost post = BlogPost.builder().title("Hello").body("World").build();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Getter
@Builder(toBuilder = true)
@GenerateStack
@GenerateFrontend
@GenerateTests(performance = true)
@Persistence(listeners = BlogPostTotalListener.class)
@Patch(allowed = {
    PatchStrategy.MERGE_DTO, PatchStrategy.MERGE_PATCH, PatchStrategy.JSON_PATCH
}, mergeNullSemantic = MergeNullSemantic.IGNORE)
public class BlogPost implements Identifiable<UUID> {

    /** Serialization version. */
    @Serial
    private static final long serialVersionUID = 1L;

    /** Maximum allowed length of the post {@code title} (matches the persistence column ceiling). */
    private static final int TITLE_MAX_LENGTH = 255;

    /** The unique identifier, server-allocated on create. */
    @Nullable
    private final UUID id;

    /** The post title. */
    @NotBlank
    @Size(max = TITLE_MAX_LENGTH)
    private final String title;

    /** The post body. */
    @NotBlank
    private final String body;

    /** A server-computed score, exposed on the response only. */
    @DtoField(readOnly = true)
    @Nullable
    private final BigDecimal computedTotal;

    @Override
    @Nullable
    public UUID getId() {

        return id;
    }

    @Override
    public boolean equals(final Object other) {

        if (this == other) {

            return true;
        }

        if (!(other instanceof final BlogPost blogPost)) {

            return false;
        }
        return id != null && id.equals(blogPost.id);
    }

    @Override
    public int hashCode() {

        return Objects.hashCode(id);
    }
}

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

package dev.daymor.ultimanexus.jvm.example.spring.frontend.only;

import java.io.Serial;
import java.util.Objects;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;

import lombok.Builder;
import lombok.Getter;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.FrontendDataAccess;
import dev.daymor.ultimanexus.jvm.annotation.GenerateClient;
import dev.daymor.ultimanexus.jvm.annotation.GenerateFrontend;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.History;
import dev.daymor.ultimanexus.jvm.annotation.ImageRenditions;
import dev.daymor.ultimanexus.jvm.annotation.StoreFile;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * A frontend-only entity: {@code @GenerateClient} + {@code @GenerateFrontend
 * (dataAccess = CLIENT)} with no {@code @GenerateStack}.
 *
 * <p>
 * The framework generates the {@code ProductResponse} / {@code ProductRequest}
 * wire records, the {@code ProductClient}, and the Vaadin and htmx views — and no
 * backend. The generated {@code ProductFrontendDataAccessor} binds the views to
 * the client over the neutral {@code ClientTransport}, so this app is a standalone
 * frontend deployable that reaches a remote backend named {@code product}.
 * </p>
 *
 * <p>
 * The product's {@code photo} is its picture: {@code photoThumbnail} declares
 * {@link ImageRenditions}, so each list row leads with a thumbnail and the form
 * sends a new photo through the typed client. The browser loads a thumbnail from
 * this application's own origin — the generated {@code ProductRenditionProxy}
 * reads it from the backend through the client — because the backend's address,
 * and a credential for it, belong to the server alone.
 * </p>
 *
 * <p>
 * {@link History} adds the client-bound audit-trail surface: the generated
 * {@code ProductClient} gains a {@code history} method, and the generated Vaadin
 * and htmx timeline views read the remote backend's trail through it — the
 * client peer of the service-bound timeline, so the audit trail renders on this
 * standalone frontend exactly as it does in a mono-repo app.
 * </p>
 *
 * {@snippet :
 *
 * Product product = Product.builder().name("Desk lamp").build();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Getter
@Builder(toBuilder = true)
@GenerateClient(service = "product")
@GenerateFrontend(dataAccess = FrontendDataAccess.CLIENT, backends = {
    "vaadin", "htmx"
})
@History
@GenerateTests
@StoreFile(name = "photo", contentTypes = {
    "image/png", "image/jpeg"
}, maxSize = "5MB", single = true)
@StoreFile(name = "photoThumbnail", derivedFrom = "photo", image = @ImageRenditions(aspect = "1:1", sizes = {
    Product.THUMBNAIL_SMALL, Product.THUMBNAIL_LARGE
}))
public class Product implements Identifiable<UUID> {

    /** The side of the thumbnail a list row shows. */
    static final int THUMBNAIL_SMALL = 144;

    /** The side of the thumbnail on the detail view. */
    static final int THUMBNAIL_LARGE = 512;

    /** Serialization version. */
    @Serial
    private static final long serialVersionUID = 1L;

    /** The unique identifier, server-allocated on create. */
    @Nullable
    private final UUID id;

    /** The product name. */
    @NotBlank
    private final String name;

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

        if (!(other instanceof final Product product)) {

            return false;
        }
        return id != null && id.equals(product.id);
    }

    @Override
    public int hashCode() {

        return Objects.hashCode(id);
    }
}

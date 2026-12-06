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

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Action;
import dev.daymor.ultimanexus.jvm.annotation.Bulk;
import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.BulkSafety;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.annotation.EntityConfig;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateMigration;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.Patch;
import dev.daymor.ultimanexus.jvm.annotation.PatchStrategy;
import dev.daymor.ultimanexus.jvm.annotation.PreAuth;
import dev.daymor.ultimanexus.jvm.annotation.ProblemType;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.RetiredColumn;
import dev.daymor.ultimanexus.jvm.annotation.Schedule;
import dev.daymor.ultimanexus.jvm.annotation.Secured;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * Minimal scalars-only spec record demonstrating
 * {@code @GenerateDto(mode = SINGLE)} on a <em>plain</em> record —
 * one that does not itself implement {@code Identifiable}. Because a
 * record cannot be {@code implements}-ed, the framework emits a
 * standalone {@code ProductModel implements Identifiable&lt;UUID&gt;}
 * (in the {@code .model/} sub-package) and binds <em>it</em> as the
 * application-layer domain type; this record stays a spec-only field
 * + annotation carrier and is never instantiated at runtime.
 *
 * <p>
 * The framework also emits a persistence-layer {@code ProductEntity}
 * (in {@code .persistence/}) and a unified wire {@code ProductDto}
 * record (in {@code .dto/}), bridged by two MapStruct mappers
 * ({@code ProductEntityMapper}, {@code ProductDtoMapper}).
 * </p>
 *
 * <p>
 * In SINGLE mode the generated persistence adapter
 * ({@code ProductPersistenceAdapter}) implements the output-port
 * interfaces parameterised on {@code ProductModel}, so the service
 * layer never sees the JPA entity. The adapter weaves the
 * {@code Domain ↔ Entity} mapper at every persistence boundary:
 * {@code save(model)} flows through
 * {@code mapper.toEntity(model) → repo.save → mapper.toDomain},
 * {@code findById(id)} flows through
 * {@code repo.findById(id).map(mapper::toDomain)}, and
 * {@code updateById(id, model)} loads the existing managed entity,
 * calls {@code mapper.patch(model, existing)} to merge the model's
 * patchable scalars onto it, then flushes — preserving Hibernate
 * dirty-checking, optimistic locking, and audit-column
 * auto-population.
 * </p>
 *
 * <p>
 * Creating a product also carries a per-operation {@code @PreAuth}
 * expression: an administrator whose account is suspended may not create
 * one. The route rule admits them — they hold {@code ADMIN} — so it is the
 * generated {@code @PreAuthorize}, evaluated by the method security the
 * framework enables, that refuses them with {@code 403}. The same expressions
 * read the request through {@code #body} (and the path identifier through
 * {@code #id}), and the deprecated {@code #request} spelling still resolves,
 * so no product may be named {@code Banned}.
 * </p>
 *
 * {@snippet :
 *
 * ProductModel product = ProductModel.builder().name("Parcel").price(9.99).build();
 * }
 *
 * @param  id    The unique identifier.
 * @param  name  The product name (non-nullable).
 * @param  price The unit price.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
@GenerateStack(operations = {
    CrudOperation.SAVE, CrudOperation.FIND_BY_ID, CrudOperation.FIND_ALL, CrudOperation.EXISTS_BY_ID,
    CrudOperation.UPDATE_BY_ID, CrudOperation.PATCH_BY_ID, CrudOperation.DELETE_BY_ID
}, entity = @EntityConfig(versioned = true, auditable = true))
@GenerateDto(mode = GenerateDtoMode.SINGLE)
@Bulk(operations = BulkOperation.SAVE_ALL, filterRequiredPolicy = BulkSafety.OFF)
@Patch(allowed = PatchStrategy.MERGE_DTO)
@Queryable(filterable = true, hateoas = true)
@ProblemType("product-invariant")
@Secured(
    writeRoles = "ADMIN",
    preAuthorize = @PreAuth(
        save = "!hasRole('SUSPENDED') and #request.name != 'Banned'",
        updateById = "#body.name != 'Banned' and #id != null"))
@GenerateMigration(retiredColumns = @RetiredColumn(name = "legacy_code", unusedWhen = "legacy_code IS NULL"))
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record Product(@Nullable UUID id, @NotBlank String name, @Positive Double price) {

    /**
     * Domain invariant: the unit price must be at least the name's
     * character count. A real product priceList might enforce price
     * floors per product class — this contrived rule shows how a
     * canonical-constructor check surfaces as an HTTP 422
     * {@code Unprocessable Entity} with an RFC 9457
     * {@code ProblemDetail} body, distinct from bean-validation 400s.
     */
    public Product {

        if (name != null && price != null && price < name.length()) {

            throw new IllegalArgumentException(
                "price (" + price + ") must be at least name.length() (" + name.length() + ')');
        }
    }

    /**
     * Renames the product — a self-mutation business action restricted to
     * the {@code ADMIN} role and marked idempotent, demonstrating that
     * {@code @Action(roles = ...)} weaves a method-level
     * {@code @PreAuthorize} onto the generated endpoint and
     * {@code idempotent = true} opts it into {@code Idempotency-Key}
     * replay handling.
     *
     * @param  newName The replacement name.
     * @return         A product carrying {@code newName} at the same price.
     */
    @Action(roles = "ADMIN", idempotent = true)
    public Product relabel(final String newName) {

        return new Product(id, newName, price);
    }

    /**
     * Raises the price by one — a bulk business action applied across the
     * set of products matching the request filter, demonstrating that
     * {@code @Action(bulk = true)} turns a self-mutation into a
     * collection-level {@code POST /products/bump-price?<filter>} that runs
     * the method on every matched row and reports the affected count.
     *
     * <p>
     * {@code @Schedule} additionally binds the same use case to the clock:
     * the generated registrar fires it over the whole set on the declared
     * cadence, so an operator gets the periodic run and the on-demand
     * endpoint from one method. Only a target-free action — a bulk or
     * static one — can be scheduled, because a scheduled run supplies no
     * entity to act on.
     * </p>
     *
     * @return A product priced one unit higher.
     */
    @Action(bulk = true)
    @Schedule(name = "nightly-price-bump", cron = "0 0 3 * * *", zone = "UTC")
    public Product bumpPrice() {

        return new Product(id, name, price + 1);
    }
}

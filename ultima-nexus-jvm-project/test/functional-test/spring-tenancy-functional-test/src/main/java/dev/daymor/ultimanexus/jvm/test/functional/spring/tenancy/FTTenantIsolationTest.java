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

package dev.daymor.ultimanexus.jvm.test.functional.spring.tenancy;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import dev.daymor.ultimanexus.jvm.test.functional.spring.client.HttpTestClient;
import dev.daymor.ultimanexus.jvm.test.functional.spring.writable.FTWritableTestBase;

/**
 * Verifies row-level multi-tenancy isolation for a {@code @TenantScoped}
 * entity: a resource created while one tenant is active is visible to that
 * tenant and invisible to another.
 *
 * <p>
 * The tenant rides on the header {@link #tenantHeaderName()} names. This suite
 * creates a resource under the {@code acme} tenant, then lists the collection
 * under {@code acme} (the row is present) and under {@code globex} (no rows). The
 * framework auto-populates and filters the entity's tenant discriminator, so no
 * tenant predicate appears anywhere in the request, the response body, or
 * hand-written code.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * @AutoConfigureRestTestClient
 * @Import(PostgresContainerTestConfig.class)
 * class NoteFT implements FTTenantIsolationTest {
 *
 *     @Override
 *     public String getValidInputJson() {
 *
 *         return "{\"text\":\"acme-only note\"}";
 *     }
 *
 *     // ... other template methods inherited from FTTestBase
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTWritableTestBase
 * @see    FTTenantTestBase
 * @since  0.9.0
 */
public interface FTTenantIsolationTest extends FTWritableTestBase, FTTenantTestBase {

    /** The tenant a resource is created and read back under. */
    String OWNING_TENANT = "acme";

    /**
     * The response substring present only when the paginated collection carries
     * at least one element. The default list envelope renders an empty page as
     * {@code "content":[]} and a populated page as {@code "content":[{...}]}, so
     * the opening element brace after {@code content} distinguishes the two.
     */
    String JSON_CONTENT_MARKER = "\"content\":[{";

    /**
     * Returns the tenant a resource is created and read back under. Defaults to
     * {@link #OWNING_TENANT}. Override when the application's tenant identifiers
     * differ.
     *
     * @return the owning tenant identifier
     */
    default String owningTenant() {

        return OWNING_TENANT;
    }

    /**
     * Asserts a resource created under the owning tenant appears in that tenant's
     * collection and is absent from another tenant's collection.
     */
    @Test
    @DisplayName("A resource is visible to its owning tenant and invisible to another tenant")
    default void shouldIsolateResourceByTenant() {

        // Arrange — create one resource under the owning tenant
        requestClientAsTenant(owningTenant()).post()
            .uri(getBasePath())
            .contentType(MediaType.APPLICATION_JSON)
            .body(getValidInputJson())
            .exchange()
            .expectStatus()
            .isCreated();

        // Act — list the collection as each tenant
        final String owningBody = listAsTenant(owningTenant());
        final String otherBody = listAsTenant(otherTenant());

        // Assert — the owning tenant sees the row, the other tenant sees nothing
        Assertions.assertTrue(owningBody.contains(JSON_CONTENT_MARKER) && !otherBody.contains(JSON_CONTENT_MARKER),
            () -> "tenant isolation broke: owning=" + owningBody + " other=" + otherBody);
    }

    /**
     * Lists the collection as the given tenant and returns the raw response body.
     *
     * @param  tenant the tenant to list under
     * @return        the response body as a string
     */
    private String listAsTenant(final String tenant) {

        final HttpTestClient client = requestClientAsTenant(tenant);
        final byte[] body = client.get()
            .uri(getBasePath())
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .returnResult()
            .getResponseBodyContent();

        if (body == null) {

            return "";
        }
        return new String(body, StandardCharsets.UTF_8);
    }
}

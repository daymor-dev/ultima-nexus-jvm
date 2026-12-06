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

import com.squareup.javapoet.JavaFile;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link EntityOwnershipContributionGenerator}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class EntityOwnershipContributionGeneratorTest {

    /** Test package for the generated bean. */
    private static final String PACKAGE = "com.example";

    /** Test entity simple name. */
    private static final String ENTITY = "Tag";

    /** Test processor identifier embedded in {@code @Generated}. */
    private static final String PROCESSOR = "com.example.TestProcessor";

    /** The administrator role permitted to curate the shared rows. */
    private static final String ADMIN = "ADMIN";

    /** The scalar owning property of the unshared fixture. */
    private static final String OWNER = "owner";

    /** The owning property the test entity declares. */
    private static final String ACCOUNT = "account";

    @Test
    void shouldEmitTheDeclaredPathAndSharedRolesAsData() {

        final OwnershipConfig ownership = new OwnershipConfig(true, "account.id", List.of(ADMIN), true, "", "");

        final String source = generate(ownership);

        assertThat(source).as("the declaration travels to runtime as data, not as generated branches")
            .contains("OwnershipPolicy.direct(\"account\", \"account.id\", List.of(\"ADMIN\"), true, \"\")")
            .contains("return \"Tag\"")
            .contains("implements EntityOwnershipContribution")
            .contains("@Component");
    }

    @Test
    void shouldEmitAnEmptyRoleListWhenNobodyMayWriteTheSharedRows() {

        final OwnershipConfig ownership = new OwnershipConfig(true, ACCOUNT, List.of(), true, "", "");

        final String source = generate(ownership);

        assertThat(source).contains("OwnershipPolicy.direct(\"account\", \"account\", List.of(), true, \"\")");
    }

    @Test
    void shouldCarryTheSharedRowsBeingUnreadable() {

        final OwnershipConfig ownership = new OwnershipConfig(true, OWNER, List.of(), false, "", "");

        final String source = generate(ownership);

        // sharedReadable = false makes the owner mandatory for reads too, so an unowned row is
        // invisible rather than common — the flag has to survive the trip to runtime.
        assertThat(source).contains("List.of(), false, \"\")");
    }

    @Test
    void shouldNameTheBeanAfterTheEntitySoOneExistsPerOwnedEntity() {

        final JavaFile file = EntityOwnershipContributionGenerator.generate(PACKAGE, ENTITY,
            new OwnershipConfig(true, ACCOUNT, List.of(), true, "", ""), "", PROCESSOR);

        assertThat(file.typeSpec.name).isEqualTo("TagEntityOwnershipContribution");
        assertThat(file.packageName).isEqualTo(PACKAGE);
    }

    private static String generate(final OwnershipConfig ownership) {

        return EntityOwnershipContributionGenerator.generate(PACKAGE, ENTITY, ownership, "", PROCESSOR).toString();
    }

    @Test
    void shouldCarryThePublishedPropertyToRuntime() {

        final OwnershipConfig ownership = new OwnershipConfig(true, OWNER, List.of(), false, "shared", "");

        final String source = generate(ownership);

        assertThat(source).contains("OwnershipPolicy.direct(\"owner\", \"owner\", List.of(), false, \"shared\")");
    }

    @Test
    void shouldDeclareAnEntityOwnedThroughItsParentByNamingTheParent() {

        final String source = EntityOwnershipContributionGenerator
            .generate(PACKAGE, "PlaylistEntry", OwnershipConfig.throughParent("playlist"), "Playlist", PROCESSOR)
            .toString();

        assertThat(source).contains("OwnershipPolicy.throughParent(\"playlist\", \"Playlist\")")
            .doesNotContain("OwnershipPolicy.direct(");
    }
}

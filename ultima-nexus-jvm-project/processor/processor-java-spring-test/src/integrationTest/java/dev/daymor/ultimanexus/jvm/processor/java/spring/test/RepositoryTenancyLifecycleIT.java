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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.daymor.ultimanexus.jvm.processor.common.testing.CompilationPaths;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration test proving the generated repository suite of a tenant-scoped entity binds its tenant before the test
 * transaction opens.
 *
 * <p>
 * A {@code @DataJpaTest} runs each test in a transaction begun before any {@code @BeforeEach} method, and beginning
 * it opens the Hibernate session, which refuses to open with no tenant bound. The tenant is therefore bound in a
 * {@code @BeforeTransaction} method and cleared in an {@code @AfterTransaction} one.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RepositoryTenancyLifecycleIT {

    /** The import of the tenant-scope annotation. */
    private static final String TENANT_IMPORT = "import dev.daymor.ultimanexus.jvm.annotation.TenantScoped;\n";

    @Test
    void shouldBindTheTestTenantBeforeTheTestTransactionOpens(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final String source = GenerateTestsProcessorBundleIT.entitySource("@GenerateStack\n@TenantScoped\n",
            "import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;\n" + TENANT_IMPORT, "");

        GenerateTestsProcessorBundleIT.GENERATE_TESTS.compile(paths,
            GenerateTestsProcessorBundleIT.writeEntity(paths, source));
        final String suite = Files.readString(
            GenerateTestsProcessorBundleIT.generated(paths, GenerateTestsProcessorBundleIT.REPOSITORY_IT_SUFFIX));

        assertThat(suite).contains("@BeforeTransaction\n    public void bindTestTenant()")
            .contains("@AfterTransaction\n    public void clearTestTenant()")
            .doesNotContain("@BeforeEach\n    public void bindTestTenant()");
    }
}

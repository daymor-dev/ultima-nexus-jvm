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

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link PrivacyControllerClassGenerator}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PrivacyControllerClassGeneratorTest {

    /** Test package for the generated controller. */
    private static final String PACKAGE = "com.example";

    /** Test data-subject entity simple name. */
    private static final String SUBJECT = "Customer";

    /** The constructor parameter injecting the access policy. */
    private static final String POLICY_PARAM = "SubjectAccessPolicy accessPolicy";

    /** The accessor handing the policy to the controller base. */
    private static final String POLICY_GETTER = "public SubjectAccessPolicy getSubjectAccessPolicy()";

    /** The statement opening a generated role set. */
    private static final String SET_OF = "return Set.of(";

    /** The admin role. */
    private static final String ADMIN = "ADMIN";

    /** The admin role as the generated source quotes it. */
    private static final String ADMIN_LITERAL = "\"" + ADMIN + "\"";

    /** Test processor identifier embedded in {@code @Generated}. */
    private static final String PROCESSOR = "com.example.TestProcessor";

    private static String generate(final boolean reactive) {

        return generate(reactive, List.of());
    }

    private static String generate(final boolean reactive, final List<String> roles) {

        final JavaFile file
            = new PrivacyControllerClassGenerator(PACKAGE, SUBJECT, reactive, PROCESSOR, roles).generate();
        return file.toString();
    }

    @Test
    void shouldImplementBlockingBaseWhenNotReactive() {

        final String source = generate(false);

        assertThat(source).contains("class CustomerPrivacyController implements MvcControllerPrivacy")
            .contains("@RestController")
            .contains("SubjectDataPort getSubjectDataPort");
    }

    @Test
    void shouldImplementReactiveBaseWhenReactive() {

        final String source = generate(true);

        assertThat(source).contains("class CustomerPrivacyController implements ReactiveControllerPrivacy")
            .contains("ReactiveSubjectDataPort getReactiveSubjectDataPort");
    }

    @Test
    void shouldNameTheDataSubjectWhenGenerated() {

        final String source = generate(false);

        assertThat(source).contains("public String getSubjectType()").contains("return \"Customer\"");
    }

    @Test
    void shouldResolveTenantThroughProviderWhenGenerated() {

        final String source = generate(false);

        assertThat(source).contains("ObjectProvider<TenantContext>").contains("getCurrentTenantId()");
    }

    @Test
    void shouldInjectTheAccessPolicyWhenBlocking() {

        final String source = generate(false);

        assertThat(source).contains(POLICY_PARAM).contains(POLICY_GETTER).contains("return accessPolicy");
    }

    @Test
    void shouldInjectTheAccessPolicyWhenReactive() {

        final String source = generate(true);

        assertThat(source).contains(POLICY_PARAM).contains(POLICY_GETTER);
    }

    @Test
    void shouldAdmitNoRoleBesidesTheSubjectWhenNoneAreDeclared() {

        final String source = generate(false);

        assertThat(source).contains("public Set<String> getAccessRoles()").contains("return Set.of();");
    }

    @Test
    void shouldAdmitTheDeclaredRolesWhenTheSubjectNamesThem() {

        final String source = generate(false, List.of(ADMIN, "DPO"));

        assertThat(source).contains(SET_OF + ADMIN_LITERAL + ", \"DPO\");");
    }

    @Test
    void shouldCollapseRepeatedRoleSoGeneratedSetCannotFailAtStartup() {

        final String source = generate(true, List.of(ADMIN, ADMIN));

        assertThat(source).contains(SET_OF + ADMIN_LITERAL + ");");
    }

    @Test
    void shouldFallBackToNoTenantWhenContextIsAbsent() {

        final String source = generate(false);

        assertThat(source).contains("if (context == null)").contains("return \"\"");
    }
}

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
import java.util.UUID;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.privacy.PersonalDataConfig;
import dev.daymor.ultimanexus.jvm.processor.common.privacy.PersonalFieldConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link PrivacyContributionGenerator}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PrivacyContributionGeneratorTest {

    /** Test package for the generated bean. */
    private static final String PACKAGE = "com.example";

    /** Test entity simple name. */
    private static final String ENTITY = "Order";

    /** Test processor identifier embedded in {@code @Generated}. */
    private static final String PROCESSOR = "com.example.TestProcessor";

    /** The JPQL path the test entity reaches the subject through. */
    private static final String SUBJECT_PATH = "customer.id";

    /** How many hops the test entity sits from the subject. */
    private static final int ORDER = 1;

    /** The personal field the tests declare. */
    private static final String EMAIL_FIELD = "email";

    /** The persistent entity class the generated statements target. */
    private static final ClassName ENTITY_TYPE = ClassName.get(PACKAGE + ".persistence", ENTITY + "Entity");

    /** The data subject's identifier type the request identifier is converted to. */
    private static final ClassName SUBJECT_ID_TYPE = ClassName.get(UUID.class);

    private static PersonalDataConfig configWithFields() {

        return new PersonalDataConfig(false,
            List.of(new PersonalFieldConfig(EMAIL_FIELD, "redacted@example.com", false),
                new PersonalFieldConfig("note", "", false)));
    }

    private static String generate(final PersonalDataConfig config, final String path, final int erasureOrder) {

        final JavaFile file = new PrivacyContributionGenerator(PACKAGE, ENTITY, ENTITY_TYPE, config,
            new PrivacySubjectPath(path, SUBJECT_ID_TYPE, erasureOrder), PROCESSOR).generate();
        return file.toString();
    }

    @Test
    void shouldImplementContributionSpiWhenGenerated() {

        final String source = generate(configWithFields(), SUBJECT_PATH, ORDER);

        assertThat(source).contains("class OrderSubjectDataContribution implements SubjectDataContribution")
            .contains("@Component")
            .contains(PROCESSOR);
    }

    @Test
    void shouldReportEntityTypeAndErasureOrderWhenGenerated() {

        final String source = generate(configWithFields(), SUBJECT_PATH, ORDER);

        assertThat(source).contains("return \"Order\"").contains("return 1");
    }

    @Test
    void shouldSelectThroughSubjectPathWhenReading() {

        final String source = generate(configWithFields(), SUBJECT_PATH, ORDER);

        assertThat(source).contains("SELECT e FROM OrderEntity e WHERE e.customer.id = :subjectId");
    }

    @Test
    void shouldWriteDeclaredReplacementWhenAnonymizing() {

        final String source = generate(configWithFields(), SUBJECT_PATH, ORDER);

        assertThat(source)
            .contains("UPDATE OrderEntity e SET e.email = 'redacted@example.com', e.note = NULL WHERE e.customer.id "
                + "= :subjectId");
    }

    @Test
    void shouldDeleteRowsWhenStrategyIsHardDelete() {

        final String source = generate(configWithFields(), SUBJECT_PATH, ORDER);

        assertThat(source).contains("DELETE FROM OrderEntity e WHERE e.customer.id = :subjectId")
            .contains("ErasureStrategy.HARD_DELETE");
    }

    @Test
    void shouldConvertTheTextualIdentifierOnEveryStatementWhenSubjectIsMatched() {

        final String source = generate(configWithFields(), SUBJECT_PATH, ORDER);

        assertThat(source).doesNotContain("setParameter(\"subjectId\", subject)")
            .containsOnlyOnce("setParameter(\"subjectId\", UUID.fromString(subject.subjectId())).getResultList()");
    }

    @Test
    void shouldLeaveRowsInPlaceWhenStrategyIsCryptoShred() {

        final String source = generate(configWithFields(), SUBJECT_PATH, ORDER);

        assertThat(source).contains("ErasureStrategy.CRYPTO_SHRED").contains("return 0L");
    }

    @Test
    void shouldExportEveryDeclaredFieldWhenReading() {

        final String source = generate(configWithFields(), SUBJECT_PATH, ORDER);

        assertThat(source).contains("values.put(\"email\", row.getEmail())")
            .contains("values.put(\"note\", row.getNote())");
    }

    @Test
    void shouldReadNothingWhenEntityOnlyLinksToSubject() {

        final String source = generate(new PersonalDataConfig(false, List.of()), SUBJECT_PATH, ORDER);

        assertThat(source).contains("return List.of()").doesNotContain("SELECT e FROM");
    }

    @Test
    void shouldMatchOwnIdentifierWhenEntityIsTheSubject() {

        final String source
            = generate(new PersonalDataConfig(true, List.of(new PersonalFieldConfig(EMAIL_FIELD, "", false))), "id", 0);

        assertThat(source).contains("SELECT e FROM OrderEntity e WHERE e.id = :subjectId").contains("return 0");
    }
}

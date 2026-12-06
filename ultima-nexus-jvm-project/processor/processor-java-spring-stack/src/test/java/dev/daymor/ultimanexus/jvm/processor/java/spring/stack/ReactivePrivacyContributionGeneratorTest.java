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
 * Unit tests for {@link ReactivePrivacyContributionGenerator}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactivePrivacyContributionGeneratorTest {

    /** Test package for the generated bean. */
    private static final String PACKAGE = "com.example";

    /** Test entity simple name. */
    private static final String ENTITY = "Order";

    /** Test processor identifier embedded in {@code @Generated}. */
    private static final String PROCESSOR = "com.example.TestProcessor";

    /** The column the test entity reaches the subject through. */
    private static final String SUBJECT_COLUMN = "customer_id";

    /** How many hops the test entity sits from the subject. */
    private static final int ORDER = 1;

    /** The persistent entity class the generated statements target. */
    private static final ClassName ENTITY_TYPE = ClassName.get(PACKAGE + ".persistence", ENTITY + "Entity");

    /** The data subject's identifier type the request identifier is converted to. */
    private static final ClassName SUBJECT_ID_TYPE = ClassName.get(UUID.class);

    private static PersonalDataConfig configWithFields() {

        return new PersonalDataConfig(false, List.of(new PersonalFieldConfig("email", "redacted@example.com", false),
            new PersonalFieldConfig("note", "", false)));
    }

    private static String generate(final PersonalDataConfig config, final String column, final int erasureOrder) {

        final JavaFile file = new ReactivePrivacyContributionGenerator(PACKAGE, ENTITY, ENTITY_TYPE, config,
            new PrivacySubjectPath(column, SUBJECT_ID_TYPE, erasureOrder), PROCESSOR).generate();
        return file.toString();
    }

    @Test
    void shouldImplementReactiveContributionSpiWhenGenerated() {

        final String source = generate(configWithFields(), SUBJECT_COLUMN, ORDER);

        assertThat(source)
            .contains("class OrderReactiveSubjectDataContribution implements ReactiveSubjectDataContribution")
            .contains("@Component");
    }

    @Test
    void shouldReturnReactiveTypesWhenGenerated() {

        final String source = generate(configWithFields(), SUBJECT_COLUMN, ORDER);

        assertThat(source).contains("Flux<SubjectRecord> read").contains("Mono<Long> erase");
    }

    @Test
    void shouldMatchOnSubjectColumnWhenReading() {

        final String source = generate(configWithFields(), SUBJECT_COLUMN, ORDER);

        assertThat(source).contains("Criteria.where(\"customer_id\").is(UUID.fromString(subject.subjectId()))");
    }

    @Test
    void shouldWriteDeclaredReplacementWhenAnonymizing() {

        final String source = generate(configWithFields(), SUBJECT_COLUMN, ORDER);

        assertThat(source).contains("Update.update(\"email\", \"redacted@example.com\")")
            .contains(".set(\"note\", null)");
    }

    @Test
    void shouldDeleteRowsWhenStrategyIsHardDelete() {

        final String source = generate(configWithFields(), SUBJECT_COLUMN, ORDER);

        assertThat(source).contains("template.delete(OrderEntity.class)").contains("ErasureStrategy.HARD_DELETE");
    }

    @Test
    void shouldLeaveRowsInPlaceWhenStrategyIsCryptoShred() {

        final String source = generate(configWithFields(), SUBJECT_COLUMN, ORDER);

        assertThat(source).contains("ErasureStrategy.CRYPTO_SHRED").contains("Mono.just(0L)");
    }

    @Test
    void shouldReadNothingWhenEntityOnlyLinksToSubject() {

        final String source = generate(new PersonalDataConfig(false, List.of()), SUBJECT_COLUMN, ORDER);

        assertThat(source).contains("Flux.empty()").doesNotContain("template.select");
    }
}

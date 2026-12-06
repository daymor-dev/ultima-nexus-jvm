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

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.privacy.SubjectGraph;
import dev.daymor.ultimanexus.jvm.processor.common.privacy.SubjectReference;
import dev.daymor.ultimanexus.jvm.processor.common.privacy.UnresolvedReference;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceProperty;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceElement;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;

/**
 * Unit tests for {@link PrivacyStackEmitter}.
 *
 * <p>
 * They hold the path an entity reaches the subject through: a relationship walks into the referenced entity's
 * identifier, while a {@code @SubjectId} field already is the identifier and so is matched as it stands.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
// PMD reads the mocked diagnostic error(..) verifications below as unguarded logger calls.
@SuppressWarnings("PMD.GuardLogStatement")
class PrivacyStackEmitterTest {

    /** The package the fakes and the generated artefacts live in. */
    private static final String PACKAGE = "com.example";

    /** The personal-data annotation. */
    private static final String PERSONAL_DATA = "dev.daymor.ultimanexus.jvm.annotation.PersonalData";

    /** The key annotation. */
    private static final String SUBJECT_ID = "dev.daymor.ultimanexus.jvm.annotation.SubjectId";

    /** The string type. */
    private static final String STRING_FQN = "java.lang.String";

    /** The identifier type of the subject. */
    private static final String UUID_FQN = UUID.class.getName();

    /** The field holding the subject's identifier on the token entity. */
    private static final String ACCOUNT_ID = "accountId";

    /** The relationship field on the order entity. */
    private static final String CUSTOMER = "customer";

    /** The processor name stamped on the generated sources. */
    private static final String PROCESSOR = "test.Processor";

    /** The statement fragment binding the subject. */
    private static final String BIND = " = :subjectId";

    @Test
    void shouldMatchTheKeyFieldAsItStandsWhenBlocking() {

        final String token = tokenContribution(false, UUID_FQN);

        assertThat(token).contains("e.accountId" + BIND).doesNotContain("accountId.id");
    }

    @Test
    void shouldWalkIntoTheReferencedIdentifierForRelationshipWhenBlocking() {

        final String order = orderContribution(false);

        assertThat(order).contains("e.customer.id" + BIND);
    }

    @Test
    void shouldMatchTheKeysOwnColumnWhenReactive() {

        final String token = tokenContribution(true, UUID_FQN);

        assertThat(token).contains("account_id").doesNotContain("account_id_id");
    }

    @Test
    void shouldAppendSuffixToTheForeignKeyColumnOfRelationshipWhenReactive() {

        final String order = orderContribution(true);

        assertThat(order).contains("customer_id");
    }

    @Test
    void shouldFailTheBuildWhenTheKeyIsNotOfTheSubjectsIdentifierType() {

        final SourceEnvironment environment = mock(SourceEnvironment.class);
        final List<JavaFile> sink = new ArrayList<>();

        emitToken(sink, false, STRING_FQN, environment);

        then(environment).should()
            .error(contains("not of the data subject's identifier type"), any(SourceElement.class));
        assertThat(sink).isEmpty();
    }

    @Test
    void shouldAcceptKeyOfTheSubjectsIdentifierType() {

        final SourceEnvironment environment = mock(SourceEnvironment.class);
        final List<JavaFile> sink = new ArrayList<>();

        emitToken(sink, false, UUID_FQN, environment);

        then(environment).should(never()).error(any(), any(SourceElement.class));
        assertThat(sink).isNotEmpty();
    }

    @Test
    void shouldPointAtTheSubjectIdMarkerWhenAnEntityCannotReachTheSubject() {

        final SourceEnvironment environment = mock(SourceEnvironment.class);
        final FakeSourceType stray = FakeSourceType.withProperties(PACKAGE + ".Stray", SourceShape.RECORD,
            List.of(FakeSourceProperty.of("note", STRING_FQN).withAnnotation(FakeSourceAnnotation.of(PERSONAL_DATA))),
            List.of());
        final SubjectGraph graph = new SubjectGraph(subject(), List.of(),
            List.of(new UnresolvedReference(stray, "declares @PersonalData fields but holds no reference")));

        PrivacyStackEmitter.emit(new ArrayList<>(), graph, target(false), environment);

        then(environment).should().error(contains("@SubjectId"), any(SourceElement.class));
    }

    @Test
    void shouldAdmitTheRolesTheSubjectDeclaresInTheGeneratedController() {

        final List<JavaFile> sink = new ArrayList<>();

        emitToken(sink, false, UUID_FQN, mock(SourceEnvironment.class));

        assertThat(sink).filteredOn(file -> file.typeSpec.name.endsWith("PrivacyController"))
            .singleElement()
            .satisfies(file -> assertThat(file.toString()).contains("Set.of(\"ADMIN\")"));
    }

    private static String tokenContribution(final boolean reactive, final String keyType) {

        final List<JavaFile> sink = new ArrayList<>();
        emitToken(sink, reactive, keyType, mock(SourceEnvironment.class));
        return contributionOf(sink, "RefreshToken");
    }

    private static String orderContribution(final boolean reactive) {

        final FakeSourceType customer = subject();
        final FakeSourceType order = FakeSourceType.withProperties(PACKAGE + ".Order", SourceShape.RECORD,
            List.of(FakeSourceProperty.of(CUSTOMER, customer.qualifiedName())
                .withAnnotation(FakeSourceAnnotation.of(PERSONAL_DATA))),
            List.of());
        final SubjectGraph graph
            = new SubjectGraph(customer, List.of(new SubjectReference(order, CUSTOMER, customer, 1)), List.of());
        final List<JavaFile> sink = new ArrayList<>();

        PrivacyStackEmitter.emit(sink, graph, target(reactive), mock(SourceEnvironment.class));

        return contributionOf(sink, "Order");
    }

    private static void emitToken(
        final List<JavaFile> sink, final boolean reactive, final String keyType, final SourceEnvironment environment) {

        final FakeSourceType customer = subject();
        final FakeSourceType token = FakeSourceType.withProperties(PACKAGE + ".RefreshToken", SourceShape.RECORD,
            List.of(FakeSourceProperty.of(ACCOUNT_ID, keyType).withAnnotation(FakeSourceAnnotation.of(SUBJECT_ID)),
                FakeSourceProperty.of("deviceName", STRING_FQN).withAnnotation(FakeSourceAnnotation.of(PERSONAL_DATA))),
            List.of());
        final SubjectGraph graph = new SubjectGraph(customer,
            List.of(new SubjectReference(token, ACCOUNT_ID, customer, 1, true)), List.of());

        PrivacyStackEmitter.emit(sink, graph, target(reactive), environment);
    }

    private static FakeSourceType subject() {

        return FakeSourceType
            .withProperties(PACKAGE + ".Customer", SourceShape.RECORD,
                List.of(
                    FakeSourceProperty.of("email", STRING_FQN).withAnnotation(FakeSourceAnnotation.of(PERSONAL_DATA))),
                List.of())
            .withAnnotation(FakeSourceAnnotation.of(PERSONAL_DATA)
                .with("subject", Boolean.TRUE)
                .with("accessRoles", List.of("ADMIN")));
    }

    private static PrivacyEmissionTarget target(final boolean reactive) {

        return new PrivacyEmissionTarget(PACKAGE, reactive, PROCESSOR,
            source -> ClassName.get(PACKAGE + ".persistence", source.simpleName() + "Entity"),
            ClassName.get(UUID.class));
    }

    private static String contributionOf(final List<JavaFile> sink, final String entity) {

        return sink.stream().filter(file -> file.typeSpec.name.contains(entity)).findFirst().orElseThrow().toString();
    }
}

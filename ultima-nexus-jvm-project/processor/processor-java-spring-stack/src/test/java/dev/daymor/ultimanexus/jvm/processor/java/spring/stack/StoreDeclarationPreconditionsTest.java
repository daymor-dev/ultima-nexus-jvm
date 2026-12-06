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

import java.util.EnumSet;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.schema.BusinessKeyConfig;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the declaration and store checks the {@link EntityChecks} pipeline gained when the front ends
 * stopped running them on their own: {@link DeclaredOwnershipPrecondition}, {@link BusinessKeyLookupPrecondition},
 * {@link PersistOnlyPrecondition}, {@link QueryablePaginationPrecondition} and {@link ImmutableWritesNote}. Each
 * refusal is pinned with the inert case beside it, because a check that stops firing looks exactly like a correct
 * one at the call site.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class StoreDeclarationPreconditionsTest {

    /** The owner property of the owned fixture. */
    private static final String OWNER = "owner";

    /** The business-key field of the fixture. */
    private static final String KEY_FIELD = "code";

    /** The ownership annotation, by simple name. */
    private static final String OWNED_BY = "OwnedBy";

    /** A read operation, which an immutable entity keeps. */
    private static final String READ = "FIND_ALL";

    /** The store-only annotation, by simple name. */
    private static final String PERSIST_ONLY = "PersistOnly";

    @Test
    @DisplayName("Should refuse @OwnedBy on an entity whose front end resolved no ownership")
    void shouldRefuseOwnershipWhenFrontEndResolvedNone() {

        // Arrange
        final FakeSourceType type = CheckFixtures.voucher().withAnnotation(declaring(OWNED_BY, OWNER));
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        final boolean honoured = DeclaredOwnershipPrecondition.check(StackFrontEnd.APPLICATION,
            CheckFixtures.metadataOn(OutputAdapterKind.JPA), type, environment);

        // Assert
        assertThat(honoured).isFalse();
        assertThat(environment.recorded().errors()).singleElement()
            .asString()
            .contains("@OwnedBy cannot be applied to Voucher, an entity declared inside @GenerateApplication")
            .contains("every other caller's rows")
            .contains("@GenerateStack");
    }

    @Test
    @DisplayName("Should refuse @OwnedThrough on an entity whose front end resolved no ownership")
    void shouldRefuseOwnedThroughWhenFrontEndResolvedNone() {

        // Arrange
        final FakeSourceType type = CheckFixtures.voucher().withAnnotation(declaring("OwnedThrough", "parent"));
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        final boolean honoured = DeclaredOwnershipPrecondition.check(StackFrontEnd.APPLICATION,
            CheckFixtures.metadataOn(OutputAdapterKind.JPA), type, environment);

        // Assert
        assertThat(honoured).isFalse();
        assertThat(environment.recorded().errors()).singleElement().asString().contains("@OwnedThrough cannot");
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "", "  "
    })
    @DisplayName("Should refuse an ownership declaration that names no property")
    void shouldRefuseOwnershipWhenItNamesNoProperty(final String blank) {

        // Arrange
        final FakeSourceType type = CheckFixtures.voucher().withAnnotation(declaring(OWNED_BY, blank));
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        final boolean honoured = DeclaredOwnershipPrecondition.check(StackFrontEnd.JAVA_STACK,
            CheckFixtures.metadataOn(OutputAdapterKind.JPA), type, environment);

        // Assert
        assertThat(honoured).isFalse();
        assertThat(environment.recorded().errors()).singleElement()
            .asString()
            .contains("@OwnedBy on Voucher names no property")
            .contains("Name the property");
    }

    @Test
    @DisplayName("Should accept @OwnedBy the resolved entity carries")
    void shouldAcceptOwnershipWhenEntityCarriesIt() {

        // Arrange
        final FakeSourceType type = CheckFixtures.voucher().withAnnotation(declaring(OWNED_BY, OWNER));
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        final boolean honoured = DeclaredOwnershipPrecondition.check(StackFrontEnd.JAVA_STACK,
            CheckFixtures.metadata(plan(OutputAdapterKind.JPA), CheckFixtures.ownedBy(OWNER)), type, environment);

        // Assert
        assertThat(honoured).isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "JPA", "JDBC", "JOOQ", "R2DBC"
    })
    @DisplayName("Should accept a business key on every relational store, blocking and reactive")
    void shouldAcceptBusinessKeyWhenStoreIsRelational(final String store) {

        // Arrange
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        final boolean honoured = BusinessKeyLookupPrecondition.check(new BusinessKeyConfig(List.of(KEY_FIELD), false),
            plan(OutputAdapterKind.valueOf(store)), CheckFixtures.voucher(), environment);

        // Assert
        assertThat(honoured).isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    // A store-free entity holds no row: the unique constraint the key implies has no table, and the lookup no select.
    @ParameterizedTest
    @ValueSource(strings = {
        "MESSAGING", "HTTP", "AI"
    })
    @DisplayName("Should refuse a business key on an entity that keeps no row, naming the relational stores")
    void shouldRefuseBusinessKeyWhenEntityKeepsNoRow(final String store) {

        // Arrange
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        final boolean honoured = BusinessKeyLookupPrecondition.check(new BusinessKeyConfig(List.of(KEY_FIELD), false),
            plan(OutputAdapterKind.valueOf(store)), CheckFixtures.voucher(), environment);

        // Assert
        assertThat(honoured).isFalse();
        assertThat(environment.recorded().errors()).singleElement()
            .asString()
            .contains("keeps none")
            .contains("@PersistR2dbc");
    }

    @Test
    @DisplayName("Should refuse a business key on a JPA entity served by the reactive stack")
    void shouldRefuseBusinessKeyWhenJpaEntityIsServedReactively() {

        // Arrange
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final AdapterPlan reactive
            = new AdapterPlan(EnumSet.of(InputAdapterKind.REACTIVE_REST), EnumSet.of(OutputAdapterKind.JPA));

        // Act
        final boolean honoured = BusinessKeyLookupPrecondition.check(new BusinessKeyConfig(List.of(KEY_FIELD), false),
            reactive, CheckFixtures.voucher(), environment);

        // Assert
        assertThat(honoured).isFalse();
        assertThat(environment.recorded().errors()).singleElement().asString().contains("blocking");
    }

    @Test
    @DisplayName("Should accept an entity declaring no business key on any store")
    void shouldAcceptEntityDeclaringNoBusinessKey() {

        // Arrange
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        final boolean honoured = BusinessKeyLookupPrecondition.check(CheckFixtures.noBusinessKey(),
            plan(OutputAdapterKind.MESSAGING), CheckFixtures.voucher(), environment);

        // Assert
        assertThat(honoured).isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    @DisplayName("Should refuse @PersistOnly on an entity that also names a transport")
    void shouldRefusePersistOnlyWhenEntityNamesTransport() {

        // Arrange
        final FakeSourceType type = CheckFixtures.voucher().withAnnotation(CheckFixtures.annotation(PERSIST_ONLY));
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        final boolean honoured = PersistOnlyPrecondition.check(type, plan(OutputAdapterKind.JPA), environment);

        // Assert
        assertThat(honoured).isFalse();
        assertThat(environment.recorded().errors()).singleElement().asString().contains("reachable from nowhere");
    }

    @Test
    @DisplayName("Should accept @PersistOnly on an entity reachable from nowhere")
    void shouldAcceptPersistOnlyWhenEntityNamesNoTransport() {

        // Arrange
        final FakeSourceType type = CheckFixtures.voucher().withAnnotation(CheckFixtures.annotation(PERSIST_ONLY));
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        final boolean honoured = PersistOnlyPrecondition.check(type,
            new AdapterPlan(EnumSet.noneOf(InputAdapterKind.class), EnumSet.of(OutputAdapterKind.JPA)), environment);

        // Assert
        assertThat(honoured).isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    @DisplayName("Should refuse an unknown pagination mode")
    void shouldRefusePaginationWhenModeIsUnknown() {

        // Arrange
        final FakeSourceType type = CheckFixtures.voucher().withAnnotation(paginated("PAGED"));
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        final boolean valid = QueryablePaginationPrecondition.check(type, environment);

        // Assert
        assertThat(valid).isFalse();
        assertThat(environment.recorded().errors()).singleElement()
            .asString()
            .contains("@Queryable(pagination = \"PAGED\"): unknown pagination mode");
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "OFFSET", "CURSOR"
    })
    @DisplayName("Should accept every generated pagination mode")
    void shouldAcceptPaginationWhenModeIsGenerated(final String mode) {

        // Arrange
        final FakeSourceType type = CheckFixtures.voucher().withAnnotation(paginated(mode));
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        final boolean valid = QueryablePaginationPrecondition.check(type, environment);

        // Assert
        assertThat(valid).isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    @DisplayName("Should note requested writes an immutable entity does not get")
    void shouldNoteWritesWhenEntityIsImmutable() {

        // Arrange
        final FakeSourceType type = CheckFixtures.voucher().withAnnotation(requesting("SAVE", READ));
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        ImmutableWritesNote.report(type, immutable(), environment);

        // Assert
        assertThat(environment.recorded().notes()).singleElement()
            .asString()
            .contains("@Persistence(immutable = true)")
            .contains("not generated");
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    @DisplayName("Should note nothing when an immutable entity requests only reads")
    void shouldNoteNothingWhenImmutableEntityRequestsOnlyReads() {

        // Arrange
        final FakeSourceType type = CheckFixtures.voucher().withAnnotation(requesting(READ));
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        ImmutableWritesNote.report(type, immutable(), environment);

        // Assert
        assertThat(environment.recorded().notes()).isEmpty();
    }

    private static FakeSourceAnnotation declaring(final String annotation, final String value) {

        return CheckFixtures.annotation(annotation).with("value", value);
    }

    private static FakeSourceAnnotation paginated(final String mode) {

        return CheckFixtures.annotation("Queryable").with("pagination", mode);
    }

    private static FakeSourceAnnotation requesting(final String... operations) {

        return CheckFixtures.annotation("GenerateStack").with("operations", List.of(operations));
    }

    private static AdapterPlan plan(final OutputAdapterKind output) {

        return new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(output));
    }

    private static PersistenceConfig immutable() {

        return new PersistenceConfig(true, false, false, List.of(), List.of(), false);
    }
}

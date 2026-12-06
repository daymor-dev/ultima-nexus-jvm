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

package dev.daymor.ultimanexus.jvm.application.contract.ui;

import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.client.ClientException;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for resolving the identifier a form submitted into the related row.
 *
 * <p>
 * The row must come from the rows the viewer was offered, so a case that submits an identifier outside them is the
 * one that matters most; the rest pin how a blank submission and a typed client's reference behave.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FrontendPickerTest {

    /** The label of the team the cases choose. */
    private static final String OPERATIONS = "Operations";

    /** The status a typed client answers an absent row with. */
    private static final int NOT_FOUND = 404;

    /** The status a typed client answers an unreadable row with. */
    private static final int FORBIDDEN = 403;

    /** The status of a failure that is not about the row. */
    private static final int UNAVAILABLE = 503;

    /** The property labelling a team. */
    private static final String NAME = "name";

    /** A submission that is no identifier. */
    private static final String NONSENSE = "nonsense";

    /** The relationship the cases choose. */
    private static final String TEAM = "team";

    @Test
    void shouldReturnTheOfferedRowTheIdentifierNames() {

        final UUID ops = UUID.randomUUID();
        final TeamRecord operations = new TeamRecord(ops, OPERATIONS);
        final TeamRecord docs = new TeamRecord(UUID.randomUUID(), "Docs");

        assertThat(FrontendPicker.chosen(List.of(docs, operations), ops.toString(), TEAM)).isSameAs(operations);
    }

    @Test
    void shouldChooseNothingWhenTheSubmissionIsBlankOrAbsent() {

        final List<TeamRecord> rows = List.of(new TeamRecord(UUID.randomUUID(), OPERATIONS));

        assertThat(FrontendPicker.chosen(rows, "", TEAM)).isNull();
        assertThat(FrontendPicker.chosen(rows, "  ", TEAM)).isNull();
        assertThat(FrontendPicker.chosen(rows, null, TEAM)).isNull();
    }

    @Test
    void shouldRefuseAnIdentifierThatNamesNoOfferedRow() {

        final List<TeamRecord> rows = List.of(new TeamRecord(UUID.randomUUID(), OPERATIONS));
        final String hidden = UUID.randomUUID().toString();

        assertThatThrownBy(() -> FrontendPicker.chosen(rows, hidden, TEAM)).isInstanceOf(InvalidInputException.class)
            .hasMessageContaining(hidden)
            .hasMessageContaining(TEAM);
    }

    @Test
    void shouldRefuseRequiredRelationshipWhenNothingWasChosen() {

        assertThatThrownBy(() -> FrontendPicker.required(null, TEAM)).isInstanceOf(InvalidInputException.class)
            .hasMessageContaining(TEAM);
    }

    @Test
    void shouldAnswerTheChosenRowOfRequiredRelationship() {

        final TeamRecord row = new TeamRecord(UUID.randomUUID(), OPERATIONS);

        assertThat(FrontendPicker.required(row, TEAM)).isSameAs(row);
    }

    @Test
    void shouldBuildTheRelatedTypeCarryingOnlyTheChosenIdentifier() {

        final UUID ops = UUID.randomUUID();
        final List<TeamRecord> rows = List.of(new TeamRecord(ops, OPERATIONS));

        final TeamReference reference = FrontendPicker.referenceTo(TeamReference.class, rows, ops.toString(), TEAM);

        assertThat(reference).isNotNull();
        assertThat(reference.id()).isEqualTo(ops);
    }

    @Test
    void shouldRefuseToReferenceAnIdentifierThatNamesNoOfferedRow() {

        final List<TeamRecord> rows = List.of(new TeamRecord(UUID.randomUUID(), OPERATIONS));
        final String hidden = UUID.randomUUID().toString();

        assertThatThrownBy(() -> FrontendPicker.referenceTo(TeamReference.class, rows, hidden, TEAM))
            .isInstanceOf(InvalidInputException.class);
    }

    @Test
    void shouldExplainWhenTheRelatedTypeCannotBeBuilt() {

        final UUID ops = UUID.randomUUID();
        final List<TeamRecord> rows = List.of(new TeamRecord(ops, OPERATIONS));

        assertThatThrownBy(() -> FrontendPicker.referenceTo(Unbuildable.class, rows, ops.toString(), TEAM))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("builder()");
    }

    @Test
    void shouldLookTheRowUpByIdentifierWhenThePickerOffersOnlyPage() {

        final UUID ops = UUID.randomUUID();
        final TeamRecord operations = new TeamRecord(ops, OPERATIONS);

        assertThat(FrontendPicker.<TeamRecord, UUID>found(ops.toString(), TEAM, UUID::fromString, id -> operations))
            .isSameAs(operations);
    }

    @Test
    void shouldFindNothingWhenTheSubmissionIsBlankWithoutReadingAnyRow() {

        assertThat(FrontendPicker.<TeamRecord, UUID>found(" ", TEAM, UUID::fromString, id -> {

            throw new AssertionError("no row is read for a blank submission");
        })).isNull();
        assertThat(FrontendPicker.<TeamRecord, UUID>found(null, TEAM, UUID::fromString, id -> null)).isNull();
    }

    @Test
    void shouldRefuseAnIdentifierThatIsNotOfTheRelatedEntitysType() {

        assertThatThrownBy(() -> FrontendPicker.<TeamRecord, UUID>found(NONSENSE, TEAM, UUID::fromString, id -> null))
            .isInstanceOf(InvalidInputException.class)
            .hasMessageContaining(NONSENSE);
    }

    @Test
    void shouldRefuseRowTheReadDoesNotAnswer() {

        final UUID hidden = UUID.randomUUID();

        assertThatThrownBy(
            () -> FrontendPicker.<TeamRecord, UUID>found(hidden.toString(), TEAM, UUID::fromString, id -> {

                throw new NotFoundException(TeamRecord.class, id);
            })).isInstanceOf(InvalidInputException.class).hasMessageContaining(hidden.toString());
    }

    @Test
    void shouldRefuseRowTypedClientAnswersWithNotFoundOrForbidden() {

        final String hidden = UUID.randomUUID().toString();

        for (final int status: new int[] {
            NOT_FOUND, FORBIDDEN
        }) {

            assertThatThrownBy(() -> FrontendPicker.<TeamRecord, UUID>found(hidden, TEAM, UUID::fromString, id -> {

                throw new ClientException("refused", status, null, null);
            })).isInstanceOf(InvalidInputException.class);
        }
    }

    @Test
    void shouldNotHideTypedClientsOtherFailuresAsAnUnofferedRow() {

        final String id = UUID.randomUUID().toString();

        assertThatThrownBy(() -> FrontendPicker.<TeamRecord, UUID>found(id, TEAM, UUID::fromString, row -> {

            throw new ClientException("unavailable", UNAVAILABLE, null, null);
        })).isInstanceOf(ClientException.class);
    }

    @Test
    void shouldReferenceTheRelatedTypeOfRowFoundByIdentifier() {

        final UUID ops = UUID.randomUUID();

        final TeamReference reference = FrontendPicker.<TeamReference, UUID>foundReference(TeamReference.class,
            ops.toString(), TEAM, UUID::fromString, id -> new TeamRecord(id, OPERATIONS));

        assertThat(reference).isNotNull();
        assertThat(reference.id()).isEqualTo(ops);
        assertThat(FrontendPicker.<TeamReference, UUID>foundReference(TeamReference.class, "", TEAM, UUID::fromString,
            id -> null)).isNull();
    }

    @Test
    void shouldAnswerTheOptionOfChosenRowLabelledByItsProperty() {

        final UUID ops = UUID.randomUUID();

        assertThat(
            FrontendPicker.<UUID>optionOf(ops.toString(), NAME, UUID::fromString, id -> new TeamRecord(id, OPERATIONS)))
            .isEqualTo(new FrontendOption(ops.toString(), OPERATIONS));
    }

    @Test
    void shouldAnswerNoOptionForRowTheViewerMayNotRead() {

        assertThat(FrontendPicker.<UUID>optionOf(UUID.randomUUID().toString(), NAME, UUID::fromString, id -> {

            throw new NotFoundException(TeamRecord.class, id);
        })).isNull();
        assertThat(FrontendPicker.<UUID>optionOf("", NAME, UUID::fromString, id -> null)).isNull();
    }

    @Test
    void shouldTrimWhatWasTypedAndMatchEveryRowWhenNothingWas() {

        assertThat(FrontendPicker.termOf("  ops ")).isEqualTo("ops");
        assertThat(FrontendPicker.termOf("  ")).isNull();
        assertThat(FrontendPicker.termOf(null)).isNull();
    }

    @Test
    void shouldReadTheIdentifierOfRowAsTextAndAsStored() {

        final UUID ops = UUID.randomUUID();
        final TeamRecord row = new TeamRecord(ops, OPERATIONS);

        assertThat(FrontendOptions.idOf(row)).isEqualTo(ops.toString());
        assertThat(FrontendOptions.identifierOf(row)).isEqualTo(ops);
        assertThat(FrontendOptions.idOf(null)).isNull();
    }

    /**
     * A related row as a typed client reads it.
     *
     * @param id   the identifier.
     * @param name the label.
     */
    record TeamRecord(UUID id, String name) {}

    /**
     * The related type a request carries, built through its builder.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    public static final class TeamReference {

        /** The identifier. */
        private final @Nullable UUID identifier;

        private TeamReference(final @Nullable UUID identifier) {

            this.identifier = identifier;
        }

        /**
         * Starts a reference.
         *
         * @return the builder.
         */
        public static Builder builder() {

            return new Builder();
        }

        /**
         * Returns the identifier.
         *
         * @return the identifier.
         */
        public @Nullable UUID id() {

            return identifier;
        }

        /**
         * Builds a reference.
         *
         * @author Malcolm Rozé
         * @since  0.9.0
         */
        public static final class Builder {

            /** The identifier. */
            private @Nullable UUID identifier;

            /**
             * Sets the identifier.
             *
             * @param  value the identifier.
             * @return       this builder.
             */
            public Builder id(final UUID value) {

                this.identifier = value;
                return this;
            }

            /**
             * Builds the reference.
             *
             * @return the reference.
             */
            public TeamReference build() {

                return new TeamReference(identifier);
            }
        }
    }

    /**
     * A related type with no builder.
     *
     * @param id the identifier.
     */
    record Unbuildable(UUID id) {}
}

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

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests the audit stamping {@link R2dbcOutputAdapterGenerator} emits for an auditable entity.
 *
 * <p>
 * Spring Data R2DBC's own auditing callback decides between "created" and "modified" from whether the entity looks
 * new, which an adapter that assigns the identifier itself defeats, and the conditional writer is a statement that
 * runs no entity callback at all. The generated adapter therefore stamps the entity itself, on every write path, from
 * one mark per write, and the author is read from the subscription's Reactor context.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class R2dbcAuditAdapterGeneratorTest {

    /** The mark of one write, taken on subscription so the author is read from the request's context. */
    private static final String MARK = "audit.mark().flatMap(mark -> {";

    /** The builder calls that stamp the four audit properties from one mark. */
    private static final String STAMP
        = ".createdAt(mark.at()).createdBy(mark.by()).lastModifiedAt(mark.at()).lastModifiedBy(mark.by()).build()";

    /** The stamped copy of the entity a write received with an identifier assigned. */
    private static final String STAMPED_FROM_ID = "final AccountEntity stamped = withId.toBuilder()";

    /** The class name token of the reactive audit runtime. */
    private static final String AUDIT_STAMP = "ReactiveAuditStamp";

    /** The signature of the create. */
    private static final String SAVE = "save(final AccountEntity model)";

    /** The signature of the replacement. */
    private static final String UPDATE = "updateById(final UUID id, final AccountEntity model)";

    /** The signature of the compare-and-set write. */
    private static final String UPDATE_IF = "updateByIdIf(final UUID id";

    /** The signature of the compare-and-set write by field name. */
    private static final String UPDATE_FIELDS_IF = "updateFieldsByIdIf(final UUID id";

    @Test
    void shouldResolveTheAuditorLazilyThroughAnObjectProviderWhenAuditable() {

        final String code = R2dbcAdapterFixtures.generateAuditable();

        assertThat(code).contains("private final " + AUDIT_STAMP + " audit;")
            .contains("final ObjectProvider<ReactiveAuditorAware<String>> auditors")
            .contains("this.audit = new " + AUDIT_STAMP + "(auditors::getIfAvailable);");
    }

    @Test
    void shouldStampTheCreateFromOneMarkTakenOnSubscription() {

        final String body = bodyOf(R2dbcAdapterFixtures.generateAuditable(), SAVE);

        assertThat(body).contains(MARK).contains(STAMPED_FROM_ID + STAMP).contains("return template.insert(stamped)");
    }

    @Test
    void shouldStampTheReplacementThroughTheWriterThatLeavesTheCreationColumnsAlone() {

        final String body = bodyOf(R2dbcAdapterFixtures.generateAuditable(), UPDATE);

        assertThat(body).contains(MARK)
            .contains(STAMPED_FROM_ID + STAMP)
            .contains("return conditionalWriter.updateWithin(stamped, Criteria.empty())")
            .doesNotContain("template.update(");
    }

    @Test
    void shouldStampTheReplacementWithinTheOwnerScopeWhenAuditableAndOwned() {

        final String body
            = bodyOf(R2dbcAdapterFixtures.generateAuditableOwned(), "updateById(final OwnershipScope scope");

        assertThat(body).contains(MARK).contains("conditionalWriter.updateWithin(stamped, ");
    }

    @Test
    void shouldStampTheConditionalWrite() {

        final String body = bodyOf(R2dbcAdapterFixtures.generateAuditable(), UPDATE_IF);

        assertThat(body).contains(MARK)
            .contains("final AccountEntity stamped = model.toBuilder().id(id).build().toBuilder()" + STAMP)
            .contains("conditionalWriter.updateIf(stamped, ");
    }

    @Test
    void shouldWidenTheNamedFieldsByTheLastModificationPropertiesWhenWritingByFieldName() {

        final String body = bodyOf(R2dbcAdapterFixtures.generateAuditable(), UPDATE_FIELDS_IF);

        assertThat(body).contains(MARK)
            .contains("conditionalWriter.updateFieldsIf(stamped, AuditStamp.withModified(fields), ");
    }

    @Test
    void shouldStampTheOwnedConditionalWriteInsideTheScopedStatement() {

        final String body = bodyOf(R2dbcAdapterFixtures.generateAuditableOwned(),
            "updateByIdIf(final OwnershipScope scope, final UUID id");

        assertThat(body).contains(MARK).contains("conditionalWriter.updateIf(stamped, ownership.narrow(");
    }

    @Test
    void shouldStampVersionedAuditableEntityThroughTheVersionCheckingWriter() {

        final String body = bodyOf(R2dbcAdapterFixtures.generateAuditableVersioned(), UPDATE);

        assertThat(body).contains(MARK).contains("conditionalWriter.updateWithin(stamped, Criteria.empty())");
    }

    @Test
    void shouldCarryNoAuditStampWhenNotAuditable() {

        final String code = R2dbcAdapterFixtures.generate();

        assertThat(code).doesNotContain(AUDIT_STAMP).doesNotContain("ObjectProvider").doesNotContain("audit");
        assertThat(bodyOf(code, SAVE)).doesNotContain("mark");
    }

    private static String bodyOf(final String code, final String signature) {

        final int start = code.indexOf(signature);

        assertThat(start).as("the generated adapter declares " + signature).isNotNegative();

        final int next = code.indexOf("\n    @Override", start);

        if (next < 0) {

            return code.substring(start);
        }
        return code.substring(start, next);
    }
}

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

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;

/**
 * How a generated functional suite has to authenticate to see the rows it writes
 * on an entity declaring {@code @OwnedBy}.
 *
 * <p>
 * Every generated read is narrowed to the caller's own rows, so a suite that
 * writes a row and then reads it back has to be the same subject for both — and
 * the subject an ownership resolver reads is the token's {@code sub} claim. The
 * suite therefore mints its token for a fixed subject and seeds the owner field
 * with that <em>same</em> value; either half alone leaves the row written by one
 * identity and looked for by another, which is exactly the shape a correct
 * narrowing hides as an empty result.
 * </p>
 *
 * <p>
 * Only a {@code String} owner column is planned for. A relationship owner names
 * a foreign key whose value is another row's generated id, which the suite does
 * not know when it builds the body — and guessing one would post a reference to
 * a row that does not exist. Such an entity resolves to {@link #none()} here, so
 * the suite keeps the behaviour it had and the gap stays visible as a failing
 * read rather than as an assertion against a value the generator invented.
 * </p>
 *
 * {@snippet :
 *
 * OwnershipTestPlan plan = OwnershipTestPlan.resolve(metadata);
 *
 * if (plan.applies()) {
 *
 *     body.append(plan.ownerFieldName()).append("\":\"").append(plan.subject());
 * }
 * }
 *
 * @param  applies        whether the suite must authenticate as an owning subject.
 * @param  ownerFieldName the entity property carrying the owner, empty when the
 *                        plan does not apply.
 * @param  subject        the {@code sub} claim the suite mints and the value it
 *                        seeds into the owner field.
 * @param  seedsOverHttp  whether the suite seeds rows through the server rather than
 *                        through the repository, which decides who stamps the owner.
 * @author                Malcolm Rozé
 * @see                   dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional.SecuredAccessMethods
 * @since                 0.9.0
 */
public record OwnershipTestPlan(boolean applies, String ownerFieldName, String subject, boolean seedsOverHttp) {

    /**
     * The subject every owned suite authenticates as.
     *
     * <p>
     * A literal rather than the shared {@code ft-test-user} default, so the value
     * seeded into the owner column names the reason it is there when it turns up
     * in a failing assertion or a leftover row.
     * </p>
     */
    public static final String OWNER_SUBJECT = "ft-owner-subject";

    /** The plan for an entity whose rows belong to nobody in particular. */
    private static final OwnershipTestPlan NONE = new OwnershipTestPlan(false, "", OWNER_SUBJECT, false);

    /**
     * Returns the plan for an entity declaring no enforceable string ownership.
     *
     * @return the absent plan.
     */
    public static OwnershipTestPlan none() {

        return NONE;
    }

    /**
     * Resolves how the entity's generated suite must authenticate.
     *
     * @param  metadata the entity metadata.
     * @return          the plan, {@link #none()} when the suite needs no owning
     *                  subject.
     */
    public static OwnershipTestPlan resolve(final EntityMetadata metadata) {

        final OwnershipConfig ownership = metadata.ownership();

        if (!ownership.enabled() || ownership.reachesThroughRelationship()) {

            return none();
        }

        final String owner = subjectProperty(metadata);

        if (!ownership.derived() && !isWritableStringProperty(metadata, owner)) {

            return none();
        }

        return new OwnershipTestPlan(true, owner, OWNER_SUBJECT, metadata.adapterPlan().seededOverHttp());
    }

    // An entity owned through a parent has no owner property of its own for the suite to seed.
    private static String subjectProperty(final EntityMetadata metadata) {

        if (metadata.ownership().derived()) {

            return "";
        }
        return metadata.ownership().ownerProperty();
    }

    private static boolean isWritableStringProperty(final EntityMetadata metadata, final String owner) {

        final TypeName string = ClassName.get(String.class);

        for (final PropertyDescriptor property: metadata.properties()) {

            if (property.fieldName().equals(owner)) {

                return string.equals(property.type());
            }
        }
        return false;
    }

    /**
     * Whether the named property is the owner this plan seeds.
     *
     * @param  fieldName the property name.
     * @return           {@code true} when the property carries the owner.
     */
    public boolean ownsField(final String fieldName) {

        return applies && ownerFieldName.equals(fieldName);
    }

    /**
     * The owner a test-data builder writes, or nothing when the server decides it.
     *
     * <p>
     * Only a suite seeding through the repository needs a value here: that path skips
     * the request entirely, so an unstamped owner belongs to nobody the suite can
     * authenticate as. A suite seeding over HTTP must leave it out — the server stamps
     * it from the caller's own scope, and a body naming somebody else is refused. A
     * builder that stamped unconditionally therefore broke every cross-entity link
     * seed, because the host suite authenticates as itself while the target's builder
     * had named a different subject.
     * </p>
     *
     * @return the owner literal, or {@code null} to leave the field unset.
     */
    public @Nullable CodeBlock seededOwner() {

        if (seedsOverHttp) {

            return null;
        }

        return CodeBlock.of("$S", subject);
    }
}

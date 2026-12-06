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

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

import dev.daymor.ultimanexus.jvm.processor.common.privacy.PersonalDataConfig;
import dev.daymor.ultimanexus.jvm.processor.common.privacy.PersonalFieldConfig;

/**
 * The JPQL a privacy request is answered with for one entity.
 *
 * <p>
 * Builds the three statements a contribution issues — read the subject's
 * rows, delete them, or overwrite their personal fields — from the entity's
 * declared configuration and its path to the subject. Kept apart from the
 * generator because assembling JPQL text and assembling a Java class are
 * different jobs, and only this one is about SQL semantics.
 * </p>
 *
 * {@snippet :
 *
 * PrivacySubjectQueries queries = new PrivacySubjectQueries("OrderEntity", config, path);
 *
 * String jpql = queries.select();
 * }
 *
 * @author Malcolm Rozé
 * @see    PrivacyContributionGenerator
 * @since  0.9.0
 */
final class PrivacySubjectQueries {

    /** The JPQL parameter the subject's identifier binds to. */
    static final String SUBJECT_PARAMETER = "subjectId";

    /** The JPQL alias every generated statement binds the entity to. */
    private static final String ALIAS = " e";

    /** The JPQL fragment opening the subject predicate. */
    private static final String WHERE_CLAUSE = " WHERE e.";

    /** The JPQL fragment binding the subject parameter. */
    private static final String BIND_SUBJECT = " = :";

    /** The name JPQL knows the persistent entity by. */
    private final String entityName;

    /** The entity's resolved personal-data configuration. */
    private final PersonalDataConfig config;

    /** How the entity reaches the data subject. */
    private final PrivacySubjectPath subjectPath;

    /**
     * Creates the query set for one personal-data entity.
     *
     * @param entityName  the name JPQL knows the entity by.
     * @param config      the entity's personal-data configuration.
     * @param subjectPath how the entity reaches the data subject.
     */
    PrivacySubjectQueries(
        final String entityName, final PersonalDataConfig config, final PrivacySubjectPath subjectPath) {

        this.entityName = Objects.requireNonNull(entityName, "entityName");
        this.config = Objects.requireNonNull(config, "config");
        this.subjectPath = Objects.requireNonNull(subjectPath, "subjectPath");
    }

    /**
     * Returns the statement reading the subject's rows.
     *
     * @return the SELECT statement.
     */
    String select() {

        return "SELECT e FROM " + entityName + aliasedPredicate();
    }

    /**
     * Returns the statement removing the subject's rows outright.
     *
     * @return the DELETE statement.
     */
    String delete() {

        return "DELETE FROM " + entityName + aliasedPredicate();
    }

    /**
     * Returns the statement overwriting each personal field with its
     * declared replacement.
     *
     * @return the UPDATE statement.
     */
    String anonymize() {

        final StringBuilder query = new StringBuilder("UPDATE ").append(entityName).append(ALIAS).append(" SET ");
        final Map<String, String> assignments = new LinkedHashMap<>();

        for (final PersonalFieldConfig field: config.fields()) {

            assignments.put(field.name(), anonymizedLiteral(field));
        }
        query.append(assignments.entrySet()
            .stream()
            .map(entry -> "e." + entry.getKey() + " = " + entry.getValue())
            .reduce((left, right) -> left + ", " + right)
            .orElseThrow());
        return query.append(predicate()).toString();
    }

    /**
     * Returns the alias declaration and predicate a SELECT or DELETE needs.
     *
     * @return the aliased predicate.
     */
    private String aliasedPredicate() {

        return ALIAS + predicate();
    }

    /**
     * Returns the predicate alone, for a statement that already declared
     * the alias.
     *
     * @return the predicate.
     */
    private String predicate() {

        return WHERE_CLAUSE + subjectPath.expression() + BIND_SUBJECT + SUBJECT_PARAMETER;
    }

    private static String anonymizedLiteral(final PersonalFieldConfig field) {

        if (field.clearsToNull()) {

            return "NULL";
        }
        return "'" + field.anonymizedAs() + "'";
    }
}

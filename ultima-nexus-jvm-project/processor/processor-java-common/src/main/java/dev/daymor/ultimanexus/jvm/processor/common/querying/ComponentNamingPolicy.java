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

package dev.daymor.ultimanexus.jvm.processor.common.querying;

/**
 * Pluggable strategy controlling the wire-name of each typed-record
 * component emitted by {@link QueryRequestRecordGenerator} and
 * the query-property catalog produced by {@link SourceQueryConfigResolver}.
 *
 * <p>
 * Different transport surfaces follow different naming conventions.
 * HTTP REST (OData / Microsoft Graph / Stripe) uses
 * {@code lowerCamelCase} component names with operator suffixes
 * ({@code companyNameStartsWith}); CLI flag-style emission would
 * use {@code --kebab-case}; GraphQL input types may follow yet
 * another rule. The default implementation
 * {@link CamelCaseComponentNamingPolicy} implements the camelCase
 * REST convention.
 * </p>
 *
 * <p>
 * Implementations must be deterministic — the same
 * {@code (dottedPath, operatorPascal)} pair must always produce the
 * same component name, since the typed record is regenerated on
 * every annotation-processing round and downstream callers rely on
 * stable codegen output.
 * </p>
 *
 * {@snippet :
 *
 * ComponentNamingPolicy policy = new CamelCaseComponentNamingPolicy();
 * String component = policy.componentName("company.name", "StartsWith");
 *
 * assert "companyNameStartsWith".equals(component);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public interface ComponentNamingPolicy {

    /**
     * Returns the wire-name of the typed-record component for the
     * given dotted property path and pascal-cased operator suffix.
     *
     * @param  dottedPath     the dotted property path (e.g.
     *                        {@code "company.name"}, {@code "name"}).
     * @param  operatorPascal the pascal-cased operator suffix (e.g.
     *                        {@code "StartsWith"}, {@code "Eq"}). May
     *                        be empty when the operator contributes
     *                        no suffix (rare; reserved).
     * @return                the component name (e.g.
     *                        {@code "companyNameStartsWith"}).
     */
    String componentName(String dottedPath, String operatorPascal);
}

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
 * Default {@link ComponentNamingPolicy} producing
 * {@code lowerCamelCase} component names with the operator suffix
 * appended verbatim — matching the OData / Microsoft Graph / Stripe
 * REST convention used by the framework's HTTP surface.
 *
 * <p>
 * Examples:
 * </p>
 * <ul>
 * <li>{@code componentName("name", "Eq")} → {@code "nameEq"}.</li>
 * <li>{@code componentName("company.name", "StartsWith")} →
 * {@code "companyNameStartsWith"}.</li>
 * <li>{@code componentName("address.city", "Eq")} →
 * {@code "addressCityEq"}.</li>
 * <li>{@code componentName("departments.name", "In")} →
 * {@code "departmentsNameIn"}.</li>
 * </ul>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class CamelCaseComponentNamingPolicy implements ComponentNamingPolicy {

    /** Dot separator between dotted-path segments. */
    private static final char DOT = '.';

    @Override
    public String componentName(final String dottedPath, final String operatorPascal) {

        final String base = camelFlatten(dottedPath);
        return base + operatorPascal;
    }

    private static String camelFlatten(final String dottedPath) {

        final int firstDot = dottedPath.indexOf(DOT);

        if (firstDot < 0) {

            return dottedPath;
        }
        final StringBuilder out = new StringBuilder(dottedPath.length());
        boolean capitaliseNext = false;

        for (int idx = 0; idx < dottedPath.length(); idx++) {

            final char chr = dottedPath.charAt(idx);

            if (chr == DOT) {

                capitaliseNext = true;
                continue;
            }

            if (capitaliseNext) {

                out.append(Character.toUpperCase(chr));
                capitaliseNext = false;
            } else {

                out.append(chr);
            }
        }
        return out.toString();
    }
}

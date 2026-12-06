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

package dev.daymor.ultimanexus.jvm.processor.common.codegen;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link NamingConventions} covering snake_case,
 * kebab-case, pluralization, and REST path derivation.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class NamingConventionsTest {

    /** Single-word PascalCase input. */
    private static final String COMPANY_PASCAL = "Company";

    /** The plural of the Company fixture, shared by the pluralize and collection-name tests. */
    private static final String COMPANIES = "companies";

    /** Single-word lowercase. */
    private static final String COMPANY_LOWER = "company";

    /** Multi-word PascalCase input. */
    private static final String PRODUCT_CATEGORY_ITEM = "ProductCategoryItem";

    /** Two-word PascalCase input. */
    private static final String PRODUCT_CATEGORY = "ProductCategory";

    @Nested
    class ToSnakeCaseTests {

        @Test
        void shouldConvertSingleWordToLowercase() {

            assertThat(NamingConventions.toSnakeCase(COMPANY_PASCAL)).isEqualTo(COMPANY_LOWER);
        }

        @Test
        void shouldInsertUnderscoreBeforeUppercase() {

            assertThat(NamingConventions.toSnakeCase("CompanyName")).isEqualTo("company_name");
        }

        @Test
        void shouldHandleMultipleWords() {

            assertThat(NamingConventions.toSnakeCase(PRODUCT_CATEGORY_ITEM)).isEqualTo("product_category_item");
        }
    }

    @Nested
    class ToKebabCaseTests {

        @Test
        void shouldConvertSingleWordToLowercase() {

            assertThat(NamingConventions.toKebabCase(COMPANY_PASCAL)).isEqualTo(COMPANY_LOWER);
        }

        @Test
        void shouldInsertDashBeforeUppercase() {

            assertThat(NamingConventions.toKebabCase(PRODUCT_CATEGORY)).isEqualTo("product-category");
        }

        @Test
        void shouldHandleMultipleWords() {

            assertThat(NamingConventions.toKebabCase(PRODUCT_CATEGORY_ITEM)).isEqualTo("product-category-item");
        }
    }

    @Nested
    class PluralizeTests {

        @Test
        void shouldReturnEmptyForEmptyString() {

            assertThat(NamingConventions.pluralize("")).isEmpty();
        }

        @Test
        void shouldAppendSuffixToRegularWord() {

            assertThat(NamingConventions.pluralize("product")).isEqualTo("products");
        }

        @Test
        void shouldReplaceTrailingConsonantYwithIes() {

            assertThat(NamingConventions.pluralize(COMPANY_LOWER)).isEqualTo(COMPANIES);
        }

        @Test
        void shouldAppendEsToWordEndingInS() {

            assertThat(NamingConventions.pluralize("address")).isEqualTo("addresses");
        }

        @Test
        void shouldAppendEsToWordEndingInSh() {

            assertThat(NamingConventions.pluralize("bush")).isEqualTo("bushes");
        }

        @Test
        void shouldAppendEsToWordEndingInCh() {

            assertThat(NamingConventions.pluralize("batch")).isEqualTo("batches");
        }

        @Test
        void shouldAppendEsToWordEndingInX() {

            assertThat(NamingConventions.pluralize("box")).isEqualTo("boxes");
        }

        @Test
        void shouldAppendEsToWordEndingInZ() {

            assertThat(NamingConventions.pluralize("topaz")).isEqualTo("topazes");
        }

        @Test
        void shouldKeepTrailingVowelYandAppendS() {

            assertThat(NamingConventions.pluralize("key")).isEqualTo("keys");
        }

        @Test
        void shouldHandleIrregularPerson() {

            assertThat(NamingConventions.pluralize("person")).isEqualTo("people");
        }

        @Test
        void shouldHandleIrregularChild() {

            assertThat(NamingConventions.pluralize("child")).isEqualTo("children");
        }

        @Test
        void shouldPluralizeCategory() {

            assertThat(NamingConventions.pluralize("category")).isEqualTo("categories");
        }
    }

    @Nested
    class DecapitalizeTests {

        /** Already lowercase input. */
        private static final String ALREADY_LOWER = "already";

        @Test
        void shouldLowercaseFirstCharacter() {

            assertThat(NamingConventions.decapitalize("CompanyService")).isEqualTo("companyService");
        }

        @Test
        void shouldReturnEmptyForEmptyString() {

            assertThat(NamingConventions.decapitalize("")).isEmpty();
        }

        @Test
        void shouldHandleSingleCharacter() {

            assertThat(NamingConventions.decapitalize("A")).isEqualTo("a");
        }

        @Test
        void shouldNotChangeAlreadyLowercase() {

            assertThat(NamingConventions.decapitalize(ALREADY_LOWER)).isEqualTo(ALREADY_LOWER);
        }
    }

    @Nested
    class StripGenericsTests {

        /** Expected result for List type. */
        private static final String LIST = "List";

        /** Qualified name without generics. */
        private static final String QUALIFIED_FOO = "com.example.Foo";

        @Test
        void shouldStripSimpleGenericParameter() {

            assertThat(NamingConventions.stripGenerics("List<String>")).isEqualTo(LIST);
        }

        @Test
        void shouldStripMultipleGenericParameters() {

            assertThat(NamingConventions.stripGenerics("Map<K, V>")).isEqualTo("Map");
        }

        @Test
        void shouldReturnUnchangedWhenNoGenerics() {

            assertThat(NamingConventions.stripGenerics(QUALIFIED_FOO)).isEqualTo(QUALIFIED_FOO);
        }

        @Test
        void shouldHandleNestedGenerics() {

            assertThat(NamingConventions.stripGenerics("List<Map<K, V>>")).isEqualTo(LIST);
        }

        @Test
        void shouldHandleQualifiedNameWithGenerics() {

            assertThat(
                NamingConventions.stripGenerics("com.example.OutputPortFindById<java.util.UUID,com.example.Entity>"))
                .isEqualTo("com.example.OutputPortFindById");
        }
    }

    @Nested
    class ToRestPathTests {

        @Test
        void shouldDerivePathForSingleWord() {

            assertThat(NamingConventions.toRestPath(COMPANY_PASCAL)).isEqualTo("/companies");
        }

        @Test
        void shouldPluralizeLastSegmentOfMultiWord() {

            assertThat(NamingConventions.toRestPath(PRODUCT_CATEGORY)).isEqualTo("/product-categories");
        }

        @Test
        void shouldHandleWordEndingInS() {

            assertThat(NamingConventions.toRestPath("Address")).isEqualTo("/addresses");
        }

        @Test
        void shouldHandleSimplePlural() {

            assertThat(NamingConventions.toRestPath("Employee")).isEqualTo("/employees");
        }
    }

    @Nested
    class ToCollectionFieldNameTests {

        /** A two-word entity whose last word takes the {@code y -> ies} rule. */
        private static final String PLAYLIST_ENTRY = "PlaylistEntry";

        @Test
        void shouldPluralizeSingleWord() {

            assertThat(NamingConventions.toCollectionFieldName(COMPANY_PASCAL)).isEqualTo(COMPANIES);
        }

        @Test
        void shouldKeepWordBoundaryAndPluralizeOnlyTheLastWord() {

            assertThat(NamingConventions.toCollectionFieldName(PRODUCT_CATEGORY))
                .as("lowercasing the whole name would give \"productcategorys\", losing both the hump "
                    + "and the y -> ies rule")
                .isEqualTo("productCategories");
        }

        @Test
        void shouldPluralizeOnlyTheFinalWord() {

            assertThat(NamingConventions.toCollectionFieldName("PlayEvent")).isEqualTo("playEvents");
        }

        @Test
        void shouldMatchTheRestPathItIsTheCamelCasePeerOf() {

            assertThat(NamingConventions.toCollectionFieldName(PLAYLIST_ENTRY))
                .as("the two surfaces name the same collection and must not drift")
                .isEqualTo("playlistEntries");
            assertThat(NamingConventions.toRestPath(PLAYLIST_ENTRY)).isEqualTo("/playlist-entries");
        }

        @Test
        void shouldReturnEmptyForEmptyInput() {

            assertThat(NamingConventions.toCollectionFieldName("")).isEmpty();
        }
    }

    @Nested
    class JoinTableNamingTests {

        /** A two-word entity name, so the snake-case word boundary is exercised. */
        private static final String STUDENT_GROUP = "StudentGroup";

        @Test
        void shouldNameJoinTableOwnerFirstInSnakeCase() {

            assertThat(NamingConventions.joinTableName(STUDENT_GROUP, "Course")).isEqualTo("student_group_course");
        }

        @Test
        void shouldNameJoinColumnAfterTheReferencedEntity() {

            assertThat(NamingConventions.joinColumnName(STUDENT_GROUP)).isEqualTo("student_group_id");
        }
    }
}

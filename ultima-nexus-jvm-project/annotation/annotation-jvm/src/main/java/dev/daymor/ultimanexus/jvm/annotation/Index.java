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

package dev.daymor.ultimanexus.jvm.annotation;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Defines a database index on the generated entity table.
 *
 * {@snippet :
 * // Declaration
 * @Schema(indexes = @Index(name = "idx_company_name", columns = {"name", "status"}))
 * }
 *
 * @author Malcolm Rozé
 * @see    Schema#indexes()
 * @since  0.9.0
 */
@Target({})
@Retention(RetentionPolicy.CLASS)
public @interface Index {

    /**
     * The index name.
     *
     * @return the name, or empty for auto-derived
     */
    String name() default "";

    /**
     * The columns included in the index.
     *
     * @return the column names
     */
    String[] columns();

    /**
     * Whether the index is unique.
     *
     * @return true for a unique index
     */
    boolean unique() default false;

    /**
     * The predicate limiting which rows the index covers, without the
     * {@code WHERE} keyword.
     *
     * <p>
     * A <em>partial</em> index, and the reason it exists here is uniqueness rather
     * than size. One table holding both rows shared by everybody and rows belonging
     * to one subject cannot express "unique per owner, and unique once among the
     * shared ones" with a single constraint: SQL treats two {@code NULL} owners as
     * distinct, so {@code UNIQUE (owner, name)} permits any number of shared rows
     * with the same name. The pair of predicates
     * {@code unique = true, columns = "name", where = "owner IS NULL"} and
     * {@code unique = true, columns = {"owner", "name"}, where = "owner IS NOT NULL"}
     * says it exactly.
     * </p>
     *
     * <p>
     * Emitted verbatim into the generated migration, so it is the consumer's own SQL
     * and must be valid for the target database. Left empty the index covers every
     * row, which is the ordinary case.
     * </p>
     *
     * {@snippet :
     * @Schema(indexes = {
     *     @Index(name = "uk_tag_shared_name", columns = "name", unique = true, where = "owner IS NULL"),
     *     @Index(name = "uk_tag_owner_name", columns = {"owner", "name"}, unique = true,
     *         where = "owner IS NOT NULL")
     * })
     * }
     *
     * @return the row predicate, or empty for an index covering every row
     */
    String where() default "";
}

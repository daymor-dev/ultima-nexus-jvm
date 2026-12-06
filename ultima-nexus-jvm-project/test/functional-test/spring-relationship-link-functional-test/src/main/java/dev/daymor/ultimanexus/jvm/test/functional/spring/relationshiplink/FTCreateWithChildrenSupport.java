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

package dev.daymor.ultimanexus.jvm.test.functional.spring.relationshiplink;

import java.util.Collections;
import java.util.StringJoiner;

import dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase;

/**
 * The hooks and bodies shared by the suites exercising {@code POST
 * {parents}/with-{children}}, which stores a parent together with its children
 * in one request.
 *
 * <p>
 * The body carries the parent under its own name and the children as a list
 * named after the parent's collection. A child names no parent: it takes the one
 * being created. The suites count the stored rows through the store rather than
 * through the response, because a response built from the request would still
 * show rows the store refused.
 * </p>
 *
 * {@snippet :
 * class BookFT implements FTCreateWithChildrenTest {
 *
 *     public String createWithChildrenPath() {
 *
 *         return "/api/shelves/with-books";
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTCreateWithChildrenTest
 * @see    FTCreateWithChildrenRefusedTest
 * @since  0.9.0
 */
public interface FTCreateWithChildrenSupport extends FTTestBase {

    /**
     * Returns the path of the request storing a parent with its children.
     *
     * @return the path, for example {@code /api/shelves/with-books}.
     */
    String createWithChildrenPath();

    /**
     * Returns the parent collection's path, below the API prefix.
     *
     * @return the parent base path, for example {@code /api/shelves}.
     */
    String createWithChildrenParentBasePath();

    /**
     * Returns the member of the body and of the response holding the parent.
     *
     * @return the parent's name, for example {@code shelf}.
     */
    String createWithChildrenParentField();

    /**
     * Returns the member of the body and of the response holding the children,
     * which is also the prefix of the field path naming a refused child.
     *
     * @return the parent's collection, for example {@code books}.
     */
    String createWithChildrenCollection();

    /**
     * Returns a valid parent create body.
     *
     * @return the JSON body.
     */
    String createWithChildrenParentJson();

    /**
     * Returns a valid child create body that names no parent.
     *
     * @return the JSON body.
     */
    String createWithChildrenChildJson();

    /**
     * Returns the number of parent rows the store holds.
     *
     * @return the parent row count.
     */
    long createWithChildrenParentRows();

    /**
     * Returns the number of child rows the store holds.
     *
     * @return the child row count.
     */
    long createWithChildrenChildRows();

    /**
     * Returns the request body storing a parent with the given children.
     *
     * @param  children the JSON of each child, in order.
     * @return          the JSON body.
     */
    default String createWithChildrenBody(final String... children) {

        final StringJoiner list = new StringJoiner(",", "[", "]");

        for (final String child: children) {

            list.add(child);
        }
        return "{\""
            + createWithChildrenParentField()
            + "\":"
            + createWithChildrenParentJson()
            + ",\""
            + createWithChildrenCollection()
            + "\":"
            + list
            + '}';
    }

    /**
     * Returns the given child body repeated.
     *
     * @param  times how many children.
     * @return       the children's JSON, in order.
     */
    default String[] createWithChildrenValidChildren(final int times) {

        return Collections.nCopies(times, createWithChildrenChildJson()).toArray(String[]::new);
    }
}

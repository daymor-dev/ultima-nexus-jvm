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

package dev.daymor.ultimanexus.jvm.example.spring.crud.ownedby;

import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnedDataErasure;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves the one {@link OwnedDataErasure} bean erases an owner's rows on every
 * store an owned entity can live on, and nobody else's.
 *
 * <p>
 * The application never lists a table: reminders (JPA), bookmarks (Spring Data
 * JDBC) and checklists (jOOQ) are all erased by the same call, and the next owned
 * entity would be too. Each store is asserted from both sides in the same test, so
 * a total wipe cannot pass as a correct erasure.
 * </p>
 *
 * <p>
 * An entity owned through a parent has no owner of its own, so its rows go with the
 * parent's: the steps of a reminder, the notes of a bookmark and the items of a
 * checklist are deleted before the parent they hang off, and only the leaving
 * owner's. The children's tables are read directly, because through the API a child
 * whose parent is gone is unreachable whether or not its row was removed.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class
})
@TestPropertySource(properties = "ultima-nexus.security.filter-chain.enabled=true")
@ActiveProfiles("test")
class OwnerErasureFT {

    /** The text {@code /api/checklists}, which several cases share. */
    private static final String API_CHECKLISTS = "/api/checklists";

    /** The text {@code /api/bookmarks}, which several cases share. */
    private static final String API_BOOKMARKS = "/api/bookmarks";

    /** The text {@code /api/reminders}, which several cases share. */
    private static final String API_REMINDERS = "/api/reminders";

    /** The role both callers hold. */
    private static final String USER = "USER";

    /** The subject whose data is erased. */
    private static final String LEAVING = "erasure-leaving";

    /** The subject whose data must survive. */
    private static final String STAYING = "erasure-staying";

    /** Each store's child table, its parent column, and the parent collection the child hangs off. */
    private static final String[][] CHILDREN = {
        {
            "reminder_step", "reminder_id", API_REMINDERS
        }, {
            "bookmark_note", "bookmark_id", API_BOOKMARKS
        }, {
            "checklist_item", "checklist_id", API_CHECKLISTS
        }
    };

    /** The collections of the three stores' owned entities. */
    private static final String[] COLLECTIONS = {
        API_REMINDERS, API_BOOKMARKS, API_CHECKLISTS
    };

    /** The folder collection, whose rows reference each other. */
    private static final String FOLDERS = "/api/folders";

    /** How many folders the nesting test chains together. */
    private static final long NESTED_FOLDERS = 3;

    /** Types a JSON object body. */
    private static final ParameterizedTypeReference<Map<String, Object>> JSON_OBJECT
        = new ParameterizedTypeReference<>() {

        };

    /** Drives the running application over HTTP. */
    @Autowired
    private RestTestClient client;

    /** Mints a bearer token for any subject and roles. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    /** The erasure under test. */
    @Autowired
    private OwnedDataErasure erasure;

    /** Seeds children straight into their tables, and counts what remains. */
    @Autowired
    private JdbcTemplate jdbcTemplate;

    /** The transaction manager the erasure joins the caller's transaction of. */
    @Autowired
    private PlatformTransactionManager transactionManager;

    @Test
    void shouldCoverTheOwnedEntityOfEveryStore() {

        assertThat(erasure.entities()).contains("Reminder", "Bookmark", "Checklist", "Note", "Folder");
    }

    @Test
    void shouldEraseTheLeavingOwnersRowsOnEveryStoreAndKeepTheOthers() {

        final String[][] leaving = new String[COLLECTIONS.length][];
        final String[] staying = new String[COLLECTIONS.length];

        for (int store = 0; store < COLLECTIONS.length; store++) {

            leaving[store] = new String[] {
                create(LEAVING, COLLECTIONS[store]), create(LEAVING, COLLECTIONS[store])
            };
            staying[store] = create(STAYING, COLLECTIONS[store]);
        }

        final long erased = Objects
            .requireNonNull(new TransactionTemplate(transactionManager).execute(status -> erasure.eraseAll(LEAVING)));

        assertThat(erased).isGreaterThanOrEqualTo(COLLECTIONS.length * 2L);

        for (int store = 0; store < COLLECTIONS.length; store++) {

            for (final String gone: leaving[store]) {

                clientFor(LEAVING).get().uri(COLLECTIONS[store] + '/' + gone).exchange().expectStatus().isNotFound();
            }
            clientFor(STAYING).get().uri(COLLECTIONS[store] + '/' + staying[store]).exchange().expectStatus().isOk();
        }
    }

    @Test
    void shouldEraseTheChildrenOwnedThroughTheLeavingOwnersRowsBeforeTheirParents() {

        final UUID[][] leaving = new UUID[CHILDREN.length][];
        final UUID[] staying = new UUID[CHILDREN.length];

        for (int store = 0; store < CHILDREN.length; store++) {

            final String[] child = CHILDREN[store];
            final String leavingParent = create(LEAVING, child[2]);
            final String stayingParent = create(STAYING, child[2]);

            leaving[store] = new UUID[] {
                seed(child, leavingParent), seed(child, leavingParent)
            };
            staying[store] = seed(child, stayingParent);
        }

        Objects
            .requireNonNull(new TransactionTemplate(transactionManager).execute(status -> erasure.eraseAll(LEAVING)));

        for (int store = 0; store < CHILDREN.length; store++) {

            for (final UUID gone: leaving[store]) {

                assertThat(remaining(CHILDREN[store][0], gone)).as("%s %s", CHILDREN[store][0], gone).isZero();
            }
            assertThat(remaining(CHILDREN[store][0], staying[store])).as(CHILDREN[store][0]).isOne();
        }
    }

    private UUID seed(final String[] child, final String parentId) {

        final UUID id = UUID.randomUUID();

        jdbcTemplate.update("INSERT INTO %s (id, text, %s) VALUES (?, ?, ?)".formatted(child[0], child[1]), id,
            "erasure child", UUID.fromString(parentId));
        return id;
    }

    private long remaining(final String table, final UUID id) {

        return Objects.requireNonNull(
            jdbcTemplate.queryForObject("SELECT COUNT(*) FROM %s WHERE id = ?".formatted(table), Long.class, id));
    }

    // Folders sit in folders: the database refuses to delete one that another still points at, so the
    // eraser must detach that reference before it removes the rows, whatever order they come in.
    @Test
    void shouldEraseFoldersSittingInEachOtherAndKeepTheOthers() {

        final String top = create(LEAVING, FOLDERS);
        final String middle = createIn(LEAVING, top);
        final String leaf = createIn(LEAVING, middle);
        final String staying = create(STAYING, FOLDERS);

        final long erased = Objects
            .requireNonNull(new TransactionTemplate(transactionManager).execute(status -> erasure.eraseAll(LEAVING)));

        assertThat(erased).isGreaterThanOrEqualTo(NESTED_FOLDERS);

        for (final String gone: new String[] {
            top, middle, leaf
        }) {

            clientFor(LEAVING).get().uri(FOLDERS + '/' + gone).exchange().expectStatus().isNotFound();
        }
        clientFor(STAYING).get().uri(FOLDERS + '/' + staying).exchange().expectStatus().isOk();
    }

    private String createIn(final String subject, final String parent) {

        return post(subject, FOLDERS, "{\"title\":\"erasure probe\",\"parent\":{\"id\":\"" + parent + "\"}}");
    }

    private String create(final String subject, final String collection) {

        return post(subject, collection, "{\"title\":\"erasure probe\"}");
    }

    private String post(final String subject, final String collection, final String body) {

        final Map<String,
            Object> created = clientFor(subject).post()
                .uri(collection)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .exchange()
                .expectStatus()
                .is2xxSuccessful()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        return String.valueOf(Objects.requireNonNull(created).get("id"));
    }

    private RestTestClient clientFor(final String subject) {

        return client.mutate()
            .defaultHeader("Authorization", "Bearer " + jwtTestFactory.mintForSubject(subject, USER))
            .build();
    }
}

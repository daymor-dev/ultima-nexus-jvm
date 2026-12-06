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

package dev.daymor.ultimanexus.jvm.example.spring.frontend.children;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.test.context.ActiveProfiles;

import dev.daymor.ultimanexus.jvm.application.contract.ui.UiChildRow;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Proves the one seam every ordered-children editor shares - the generated accessor - applies the rules of the parent
 * and then of the child, whatever the transport in front of it: the same matrix (no role, wrong role, right role,
 * foreign parent) the REST, htmx, Vaadin and Compose editors are held to, asked without a transport in the way.
 *
 * <p>
 * The caller is the security context the test sets, as a transport's filter chain would. A parent the caller may not
 * see is answered as not found before the child's rules are asked; a visible parent whose child rules the caller does
 * not meet is refused, and a refused list stores nothing.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class
})
@ActiveProfiles("test")
class ChildrenAccessorAuthorizationFT {

    /** The role every caller of the notebooks holds. */
    private static final String USER = "USER";

    /** The role that may write pages. */
    private static final String EDITOR = "EDITOR";

    /** The role the pages' save expression refuses. */
    private static final String SUSPENDED = "SUSPENDED";

    /** The subject owning the notebooks. */
    private static final String OWNER = "owner";

    /** The subject owning the journal. */
    private static final String ALICE = "alice";

    /** The key of the one input of a page or an entry. */
    private static final String TEXT = "text";

    /** The text of the stored page. */
    private static final String ARRIVED = "Arrived";

    /** A row adding a page. */
    private static final UiChildRow ARRIVED_ROW = UiChildRow.added(Map.of(TEXT, ARRIVED));

    /** The accessor of the notebooks' pages. */
    @Autowired
    private NotebookPagesFrontendChildrenAccessor pages;

    /** The accessor of the journals' entries. */
    @Autowired
    private JournalEntriesFrontendChildrenAccessor entries;

    /** The notebooks' service. */
    @Autowired
    private NotebookService notebooks;

    /** The journals' service. */
    @Autowired
    private JournalService journals;

    @AfterEach
    void clearTheCaller() {

        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldStoreAndReadWhenTheCallerHoldsThePagesRoles() {

        final UUID notebook = notebook(USER, EDITOR);

        pages.replace(notebook, List.of(ARRIVED_ROW));

        assertThat(texts(pages.rows(notebook))).containsExactly(ARRIVED);
    }

    @Test
    void shouldRefuseTheReadAndTheReplaceWhenTheCallerHoldsNoRoleOfThePages() {

        final UUID notebook = notebook(USER, EDITOR);
        pages.replace(notebook, List.of(ARRIVED_ROW));
        signInAs("stranger");

        assertThatThrownBy(() -> pages.rows(notebook)).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> pages.replace(notebook, List.of())).isInstanceOf(AccessDeniedException.class);

        signInAs(OWNER, USER, EDITOR);

        assertThat(texts(pages.rows(notebook))).containsExactly(ARRIVED);
    }

    @Test
    void shouldReadButNotReplaceWhenTheCallerHoldsWrongRoleForTheWrites() {

        final UUID notebook = notebook(USER, EDITOR);
        pages.replace(notebook, List.of(ARRIVED_ROW));
        signInAs("reader", USER);

        assertThat(texts(pages.rows(notebook))).containsExactly(ARRIVED);
        assertThatThrownBy(() -> pages.replace(notebook, List.of(UiChildRow.added(Map.of(TEXT, "Smuggled")))))
            .isInstanceOf(AccessDeniedException.class);

        signInAs(OWNER, USER, EDITOR);

        assertThat(texts(pages.rows(notebook))).containsExactly(ARRIVED);
    }

    @Test
    void shouldRefuseTheWholeListAndStoreNothingWhenOnePageIsSealed() {

        final UUID notebook = notebook(USER, EDITOR);

        assertThatThrownBy(
            () -> pages.replace(notebook, List.of(ARRIVED_ROW, UiChildRow.added(Map.of(TEXT, "Sealed letter")))))
            .isInstanceOf(AccessDeniedException.class);

        assertThat(pages.rows(notebook)).isEmpty();
    }

    @Test
    void shouldRefuseOnceBeforeAnythingIsWrittenWhenTheCallerIsSuspended() {

        final UUID notebook = notebook(USER, EDITOR);
        signInAs("suspended", USER, EDITOR, SUSPENDED);

        assertThatThrownBy(() -> pages.replace(notebook, List.of(ARRIVED_ROW)))
            .isInstanceOf(AccessDeniedException.class);

        signInAs(OWNER, USER, EDITOR);

        assertThat(pages.rows(notebook)).isEmpty();
    }

    @Test
    void shouldAnswerNotFoundBeforeTheChildsRulesWhenTheParentIsAnotherSubjectsJournal() {

        signInAs(ALICE, USER);
        final UUID journal = journals.save(JournalModel.builder().title("Diary").owner(ALICE).build()).getId();
        entries.replace(journal, List.of(UiChildRow.added(Map.of(TEXT, ARRIVED))));
        signInAs("bob", USER);

        assertThatThrownBy(() -> entries.rows(journal)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> entries.replace(journal, List.of())).isInstanceOf(NotFoundException.class);

        signInAs(ALICE, USER);

        assertThat(texts(entries.rows(journal))).containsExactly(ARRIVED);
    }

    private UUID notebook(final String... roles) {

        signInAs(OWNER, roles);

        return notebooks.save(NotebookModel.builder().title("Field notes").build()).getId();
    }

    private static void signInAs(final String subject, final String... roles) {

        final String[] authorities = new String[roles.length];

        for (int index = 0; index < roles.length; index++) {

            authorities[index] = "ROLE_" + roles[index];
        }
        SecurityContextHolder.setContext(new SecurityContextImpl(UsernamePasswordAuthenticationToken
            .authenticated(subject, "n/a", AuthorityUtils.createAuthorityList(authorities))));
    }

    private static List<String> texts(final List<UiChildRow> rows) {

        return rows.stream().map(row -> row.text(TEXT)).toList();
    }
}

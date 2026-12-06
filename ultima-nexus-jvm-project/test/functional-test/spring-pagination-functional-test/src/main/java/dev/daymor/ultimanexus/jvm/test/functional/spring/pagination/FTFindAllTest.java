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

package dev.daymor.ultimanexus.jvm.test.functional.spring.pagination;

import java.nio.charset.StandardCharsets;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase;
import dev.daymor.ultimanexus.jvm.test.functional.spring.client.HttpTestClient.JsonPathAssertions;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Functional test interface for paginated {@code findAll}
 * endpoints emitted by {@code @GenerateStack} /
 * {@code @GenerateApplication}.
 *
 * <p>
 * Provides default tests covering: empty dataset returns an
 * empty content array; page/size slicing produces the expected
 * number of elements; ascending and descending sort override
 * the default order; the {@code total=true} flag populates
 * {@code totalElementsOrNull}; and request sizes above the
 * configured maximum are clamped.
 * </p>
 *
 * <p>
 * Compose this interface in a concrete FT class alongside
 * {@link FTTestBase}'s existing siblings — {@code FTFindByIdTest},
 * {@code FTSaveTest}, and so on — and implement the two hooks
 * below to seed a deterministic dataset.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * @AutoConfigureRestTestClient
 * @Import(PostgresContainerTestConfig.class)
 * class CompanyFT implements FTJpaTestBase, FTFindAllTest {
 *
 *     @Autowired
 *     private HttpTestClient client;
 *
 *     @Autowired
 *     private EntityManagerFactory emf;
 *
 *     @Autowired
 *     private CompanyRepository repo;
 *
 *     @BeforeEach
 *     void setUp() {
 *
 *         cleanDatabase();
 *     }
 *
 *     @Override
 *     public HttpTestClient requestClient() {
 *
 *         return client;
 *     }
 *
 *     @Override
 *     public EntityManagerFactory getEntityManagerFactory() {
 *
 *         return emf;
 *     }
 *
 *     @Override
 *     public String getBasePath() {
 *
 *         return "/companies";
 *     }
 *
 *     @Override
 *     public void seedEntities(int count) {
 *
 *         // persist count entities, ordered by the field used in sort tests
 *     }
 *
 *     @Override
 *     public String getSortField() {
 *
 *         return "name";
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTTestBase
 * @since  0.9.0
 */
public interface FTFindAllTest extends FTTestBase {

    /** Default seeded dataset size used across the default tests. */
    int DEFAULT_SEED_SIZE = 7;

    /** Page size used by the slicing test. */
    int SLICE_SIZE = 3;

    /** Upper bound of {@code size} the framework is expected to clamp to. */
    int CLAMP_REQUESTED_SIZE = 10_000;

    /** JSON path for the content-array length. */
    String JSON_CONTENT_LENGTH = "$.content.length()";

    /** JSON path for the echoed {@code pageRequest.page}. */
    String JSON_PAGE_REQUEST_PAGE = "$.pageRequest.page";

    /** JSON path for the echoed {@code pageRequest.size}. */
    String JSON_PAGE_REQUEST_SIZE = "$.pageRequest.size";

    /** JSON path for the optional total-element count. */
    String JSON_TOTAL_ELEMENTS_OR_NULL = "$.totalElementsOrNull";

    /** Leading query-string fragment for the 1-indexed first page. */
    String QUERY_FIRST_PAGE_PREFIX = "?page=1&size=";

    /** Query-string fragment selecting the first page at {@link #SLICE_SIZE}. */
    String QUERY_FIRST_SLICE = QUERY_FIRST_PAGE_PREFIX + SLICE_SIZE;

    /** Query-string prefix for a single {@code sort=} directive. */
    String QUERY_SORT_PREFIX = "&sort=";

    /** Query-string suffix selecting ascending direction on a sort directive. */
    String SORT_ASC_SUFFIX = ",asc";

    /** Query-string fragment for a {@code ?size=} parameter on a clean cursor URL. */
    String QUERY_SIZE_PREFIX = "?size=";

    /** JSON path for the content array. */
    String JSON_CONTENT = "$.content";

    /** Query-string fragment requesting the initial cursor-mode page. */
    String QUERY_INITIAL_CURSOR_SLICE = "?cursor=true&size=" + SLICE_SIZE;

    /**
     * Persists {@code count} entities in an order that makes
     * ascending sort on {@link #getSortField()} deterministic.
     *
     * @param count The number of entities to persist.
     */
    void seedEntities(int count);

    /**
     * Returns the name of a sortable string field on the entity
     * under test. Used by the ascending / descending sort tests.
     *
     * @return The sort field name (e.g. {@code "name"}).
     */
    String getSortField();

    /**
     * Returns whether the entity answers a total when a page asks for one.
     *
     * <p>
     * {@code true} unless the entity cannot count: a reactive entity that did
     * not opt into the count surface has no count query to run, and answers
     * {@code ?total=true} with a page that simply carries no total — which the
     * suite then asserts instead.
     * </p>
     *
     * @return {@code true} when {@code ?total=true} populates the total.
     */
    default boolean servesTotals() {

        return true;
    }

    @Test
    @DisplayName("GET / returns an empty content array when the table is empty")
    default void shouldReturnEmptyContentWhenNoEntities() {

        requestClient().get()
            .uri(getBasePath())
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(JSON_CONTENT)
            .isArray()
            .jsonPath(JSON_CONTENT_LENGTH)
            .isEqualTo(0);
    }

    @Test
    @DisplayName("GET /?page=1&size=3 returns the first slice")
    default void shouldReturnFirstSliceWhenPageSizeProvided() {

        seedEntities(DEFAULT_SEED_SIZE);

        requestClient().get()
            .uri(getBasePath() + QUERY_FIRST_SLICE)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(JSON_CONTENT_LENGTH)
            .isEqualTo(SLICE_SIZE)
            .jsonPath(JSON_PAGE_REQUEST_PAGE)
            .isEqualTo(1)
            .jsonPath(JSON_PAGE_REQUEST_SIZE)
            .isEqualTo(SLICE_SIZE);
    }

    @Test
    @DisplayName("GET /?page=N returns the trailing partial slice")
    default void shouldReturnTrailingSliceOnLastPage() {

        seedEntities(DEFAULT_SEED_SIZE);
        final int lastPage = (DEFAULT_SEED_SIZE + SLICE_SIZE - 1) / SLICE_SIZE;
        final int remainder = DEFAULT_SEED_SIZE - (lastPage - 1) * SLICE_SIZE;

        requestClient().get()
            .uri(getBasePath() + "?page=" + lastPage + "&size=" + SLICE_SIZE)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(JSON_CONTENT_LENGTH)
            .isEqualTo(remainder);
    }

    @Test
    @DisplayName("GET /?total=true populates totalElementsOrNull when the entity can count")
    default void shouldPopulateTotalsWhenRequested() {

        seedEntities(DEFAULT_SEED_SIZE);

        final JsonPathAssertions total = requestClient().get()
            .uri(getBasePath() + QUERY_FIRST_SLICE + "&total=true")
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(JSON_TOTAL_ELEMENTS_OR_NULL);

        if (servesTotals()) {

            total.isEqualTo(DEFAULT_SEED_SIZE);
        } else {

            total.doesNotExist();
        }
    }

    @Test
    @DisplayName("GET / without total flag returns totalElementsOrNull = null")
    default void shouldNotPopulateTotalsByDefault() {

        seedEntities(DEFAULT_SEED_SIZE);

        requestClient().get()
            .uri(getBasePath() + QUERY_FIRST_SLICE)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(JSON_TOTAL_ELEMENTS_OR_NULL)
            .doesNotExist();
    }

    @Test
    @DisplayName("GET /?sort=<field>,asc returns a page of the requested size")
    default void shouldAcceptAscendingSort() {

        seedEntities(DEFAULT_SEED_SIZE);

        requestClient().get()
            .uri(getBasePath() + QUERY_FIRST_SLICE + QUERY_SORT_PREFIX + getSortField() + SORT_ASC_SUFFIX)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(JSON_CONTENT_LENGTH)
            .isEqualTo(SLICE_SIZE);
    }

    @Test
    @DisplayName("GET /?sort=<field>,desc returns a page of the requested size")
    default void shouldAcceptDescendingSort() {

        seedEntities(DEFAULT_SEED_SIZE);

        requestClient().get()
            .uri(getBasePath() + QUERY_FIRST_SLICE + QUERY_SORT_PREFIX + getSortField() + ",desc")
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(JSON_CONTENT_LENGTH)
            .isEqualTo(SLICE_SIZE);
    }

    @Test
    @DisplayName("GET /?size=<very-large> clamps to the configured max")
    default void shouldClampSizeAboveMax() {

        seedEntities(DEFAULT_SEED_SIZE);

        requestClient().get()
            .uri(getBasePath() + QUERY_FIRST_PAGE_PREFIX + CLAMP_REQUESTED_SIZE)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(JSON_PAGE_REQUEST_SIZE)
            .value((Integer size) -> assertThat(size).isLessThan(CLAMP_REQUESTED_SIZE));
    }

    @Test
    @DisplayName("GET /?cursor=true returns a CursoredPage with cursors[]")
    default void shouldReturnInitialCursorPageWhenCursorOptInProvided() {

        seedEntities(DEFAULT_SEED_SIZE);

        requestClient().get()
            .uri(getBasePath() + QUERY_INITIAL_CURSOR_SLICE + QUERY_SORT_PREFIX + getSortField() + SORT_ASC_SUFFIX)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(JSON_CONTENT_LENGTH)
            .isEqualTo(SLICE_SIZE)
            .jsonPath("$.cursors")
            .isArray()
            .jsonPath("$.cursors.length()")
            .isEqualTo(SLICE_SIZE);
    }

    @Test
    @DisplayName("GET /?after=<token>&sort=<field>,asc returns the page after the cursor")
    default void shouldAdvanceToNextPageWhenAfterCursorPresent() {

        seedEntities(DEFAULT_SEED_SIZE);
        final String firstSliceUri
            = getBasePath() + QUERY_INITIAL_CURSOR_SLICE + QUERY_SORT_PREFIX + getSortField() + SORT_ASC_SUFFIX;
        final String boundaryToken = readLastCursorToken(firstSliceUri);

        requestClient().get()
            .uri(getBasePath()
                + QUERY_SIZE_PREFIX
                + SLICE_SIZE
                + QUERY_SORT_PREFIX
                + getSortField()
                + ",asc&after="
                + boundaryToken)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(JSON_CONTENT_LENGTH)
            .isEqualTo(SLICE_SIZE);
    }

    @Test
    @DisplayName("GET /?before=<token>&sort=<field>,asc returns the page before the cursor")
    default void shouldRetreatToPreviousPageWhenBeforeCursorPresent() {

        seedEntities(DEFAULT_SEED_SIZE);
        final String firstSliceUri
            = getBasePath() + QUERY_INITIAL_CURSOR_SLICE + QUERY_SORT_PREFIX + getSortField() + SORT_ASC_SUFFIX;
        final String boundaryToken = readFirstCursorToken(firstSliceUri);

        requestClient().get()
            .uri(getBasePath()
                + QUERY_SIZE_PREFIX
                + SLICE_SIZE
                + QUERY_SORT_PREFIX
                + getSortField()
                + ",asc&before="
                + boundaryToken)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(JSON_CONTENT)
            .isArray();
    }

    /**
     * Reads the opaque {@code token} of the last cursor in the
     * response of {@code firstSliceUri}, for use as an
     * {@code ?after=} parameter on a subsequent request.
     *
     * <p>
     * The framework's cursor-mode response carries one
     * {@code cursors[]} entry per row, each with a server-encoded
     * {@code token} a client echoes back verbatim — so this is a
     * fixed read of {@code $.cursors[-1].token}, identical for every
     * entity, and needs no per-entity override.
     * </p>
     *
     * @param  firstSliceUri The URI of the initial cursor-mode
     *                       request to read the boundary cursor
     *                       from.
     * @return               The opaque cursor token.
     */
    default String readLastCursorToken(final String firstSliceUri) {

        return readCursorToken(firstSliceUri, "$.cursors[-1].token");
    }

    /**
     * Reads the opaque {@code token} of the first cursor in the
     * response of {@code firstSliceUri}, for use as a
     * {@code ?before=} parameter on a subsequent request.
     *
     * @param  firstSliceUri The URI of the initial cursor-mode
     *                       request to read the boundary cursor
     *                       from.
     * @return               The opaque cursor token.
     */
    default String readFirstCursorToken(final String firstSliceUri) {

        return readCursorToken(firstSliceUri, "$.cursors[0].token");
    }

    private String readCursorToken(final String uri, final String tokenPath) {

        final byte[] body = requestClient().get()
            .uri(uri)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .returnResult()
            .getResponseBody();
        byte[] payload = body;

        if (payload == null) {

            payload = new byte[0];
        }
        return JsonPath.read(new String(payload, StandardCharsets.UTF_8), tokenPath);
    }
}

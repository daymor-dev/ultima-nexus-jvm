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

package dev.daymor.ultimanexus.jvm.processor.java.spring.schedule;

import java.time.Duration;
import java.util.List;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PatchInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.expiry.ChildlessConfig;
import dev.daymor.ultimanexus.jvm.processor.common.expiry.ExpiryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiMetaConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ExpiryRegistrarGenerator}: the registration that schedules the purge, on the blocking and
 * the reactive form of the scheduling port, carrying the declared name, cadence, table and limits.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ExpiryRegistrarGeneratorTest {

    /** The registration call of a blocking purge. */
    private static final String BLOCKING_REGISTRATION = "scheduledTaskPort.registerReporting(";

    /** The processor name of the fixtures. */
    private static final String PROCESSOR = "test.Processor";

    /** The blocking purger field. */
    private static final String JDBC_PURGER = "JdbcExpiryPurger purger";

    /** The blocking purger type. */
    private static final String JDBC_PURGER_TYPE = "JdbcExpiryPurger";

    /** The reactive purger field. */
    private static final String R2DBC_PURGER = "R2dbcExpiryPurger purger";

    /** The registration call of a reactive purge. */
    private static final String REACTIVE_REGISTRATION = "scheduledTaskPort.registerReactive(";

    /** The expiry column of the fixtures. */
    private static final String EXPIRY_COLUMN = "attempted_at";

    /** The column type constant of the fixtures. */
    private static final String INSTANT = "INSTANT";

    /** The hourly cadence of the fixtures. */
    private static final String HOURLY = "0 0 * * * *";

    /** Sample package the entity lives in. */
    private static final String PACKAGE = "com.example.security";

    /** The sample entity simple name. */
    private static final String ENTITY = "LoginAttempt";

    /** The table of the fixture. */
    private static final String TABLE = "login_attempt";

    /** The java.util package the id types come from. */
    private static final String JAVA_UTIL = "java.util";

    /** The id type name shared by the fixtures. */
    private static final String UUID_TYPE = "UUID";

    /** The schedule name of the fixture. */
    private static final String NAME = "login-attempt-expiry";

    /** The generated type name. */
    private static final String REGISTRAR = "class LoginAttemptExpiryRegistrar";

    /** A retention in days. */
    private static final int RETENTION_DAYS = 30;

    /** A batch size. */
    private static final int BATCH = 500;

    /** A batch count. */
    private static final int BATCHES = 20;

    private static EntityMetadata metadata() {

        return EntityMetadata.builder()
            .naming(PACKAGE, ENTITY, ClassName.get(PACKAGE, ENTITY), ClassName.get(PACKAGE, ENTITY + "Entity"))
            .idTypeInfo(ClassName.get(JAVA_UTIL, UUID_TYPE), ClassName.get(JAVA_UTIL, UUID_TYPE))
            .api(CrudOperationSet.all(), TABLE, PatchInfo.defaults(), ApiMetaConfig.disabled())
            .persistence(TABLE, SourceKind.RECORD, PersistenceFlags.NONE, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .propertyCatalog(List.of(), List.of())
            .build();
    }

    private static ExpiryConfig config(final String zone) {

        return new ExpiryConfig(NAME, new ExpiryConfig.Target(TABLE, "id", EXPIRY_COLUMN, INSTANT),
            new ExpiryConfig.Limits(Duration.ofDays(RETENTION_DAYS), BATCH, BATCHES),
            new ExpiryConfig.Cadence(HOURLY, zone));
    }

    private static String generate(final String zone, final boolean reactive) {

        return new ExpiryRegistrarGenerator(metadata(), config(zone), PROCESSOR, reactive).generate().toString();
    }

    @Test
    void shouldEmitConfigurationNamedAfterTheEntity() {

        final String code = generate("", false);

        assertThat(code).contains("@Configuration").contains("proxyBeanMethods = false").contains(REGISTRAR);
        assertThat(code).contains("implements InitializingBean");
        assertThat(code).contains("package " + PACKAGE);
    }

    @Test
    void shouldRegisterTheBlockingPurgeOverTheJdbcClientWhenTheEntityIsBlocking() {

        final String code = generate("", false);

        assertThat(code).contains(BLOCKING_REGISTRATION).doesNotContain("registerReactive");
        assertThat(code).contains(JDBC_PURGER).contains("JdbcClient client").doesNotContain("R2dbc");
        assertThat(code).contains("() -> purger.purge(policies.resolve(NAME, DECLARED))");
    }

    @Test
    void shouldRegisterThePurgePublisherOverTheDatabaseClientWhenTheEntityIsReactive() {

        final String code = generate("", true);

        assertThat(code).contains(REACTIVE_REGISTRATION).doesNotContain(BLOCKING_REGISTRATION);
        assertThat(code).contains(R2DBC_PURGER).contains("DatabaseClient client");
        assertThat(code).doesNotContain(JDBC_PURGER_TYPE).doesNotContain("JdbcClient");
    }

    @Test
    void shouldCarryTheDeclaredNameTableColumnsAndColumnType() {

        final String code = generate("", false);

        assertThat(code).contains("NAME = \"" + NAME + "\"");
        assertThat(code)
            .contains("new ExpiryTarget(NAME, \"" + TABLE + "\", \"id\", \"attempted_at\", " + "ExpiryColumn.INSTANT)");
    }

    @Test
    void shouldCarryTheDeclaredPolicyAsTheDefaultTheOperatorMayRetune() {

        final String code = generate("", false);

        assertThat(code).contains("new ExpiryPolicy(Duration.ofMillis("
            + Duration.ofDays(RETENTION_DAYS).toMillis()
            + "L), "
            + BATCH
            + ", "
            + BATCHES
            + ")");
        assertThat(code).contains("getIfAvailable(ExpiryPolicies::declared)");
    }

    @Test
    void shouldScheduleOnTheDeclaredCronInTheDeclaredZone() {

        assertThat(generate("Europe/Paris", false))
            .contains("ScheduleDefinition.cron(NAME, \"0 0 * * * *\", ZoneId.of(\"Europe/Paris\"), Duration.ZERO)");
        assertThat(generate("", false)).contains("ZoneId.systemDefault()");
    }

    @Test
    void shouldNameTheRegistrarAfterTheEntity() {

        assertThat(ExpiryRegistrarGenerator.registrarSimpleName(metadata())).isEqualTo("LoginAttemptExpiryRegistrar");
    }

    @Test
    void shouldCarryFlagSpentColumnsIntoTheTarget() {

        final ExpiryConfig flagged = new ExpiryConfig(NAME,
            new ExpiryConfig.Target(TABLE, "id", EXPIRY_COLUMN, INSTANT, new ExpiryConfig.Spent("revoked", "")),
            new ExpiryConfig.Limits(Duration.ZERO, BATCH, BATCHES), new ExpiryConfig.Cadence(HOURLY, ""));

        final String code = new ExpiryRegistrarGenerator(metadata(), flagged, PROCESSOR, false).generate().toString();

        assertThat(code).contains("ExpiryColumn.INSTANT, SpentColumn.flag(\"revoked\"))");
        assertThat(code).contains("new ExpiryPolicy(Duration.ofMillis(0L), " + BATCH + ", " + BATCHES + ")");
    }

    @Test
    void shouldCarryMomentSpentColumnsAndTheirRetentionIntoTheTargetAndThePolicy() {

        final ExpiryConfig consumed = new ExpiryConfig(NAME,
            new ExpiryConfig.Target(TABLE, "id", EXPIRY_COLUMN, INSTANT,
                new ExpiryConfig.Spent("consumed_at", "OFFSET_DATE_TIME")),
            new ExpiryConfig.Limits(Duration.ZERO, BATCH, BATCHES, Duration.ofMinutes(RETENTION_DAYS)),
            new ExpiryConfig.Cadence(HOURLY, ""));

        final String code = new ExpiryRegistrarGenerator(metadata(), consumed, PROCESSOR, true).generate().toString();

        assertThat(code).contains("SpentColumn.moment(\"consumed_at\", ExpiryColumn.OFFSET_DATE_TIME)");
        assertThat(code).contains(", Duration.ofMillis(" + Duration.ofMinutes(RETENTION_DAYS).toMillis() + "L))");
    }

    @Test
    void shouldNotMentionSpentRowsWhenNoneAreDeclared() {

        assertThat(generate("", false)).doesNotContain("SpentColumn");
    }

    private static String childless(final boolean reactive) {

        final ChildlessConfig config = new ChildlessConfig("login-attempt-childless",
            new ChildlessConfig.Target(TABLE, "id", "created_at", INSTANT,
                List.of(new ChildlessConfig.Child("token", "family_id"),
                    new ChildlessConfig.Child("device", "owner_id"))),
            new ExpiryConfig.Limits(Duration.ofHours(1), BATCH, BATCHES), new ExpiryConfig.Cadence(HOURLY, ""));

        return new ExpiryRegistrarGenerator(metadata(), config, PROCESSOR, reactive).generate().toString();
    }

    @Test
    void shouldGenerateTheChildlessRegistrarWithEveryChildInTheTarget() {

        final String code = childless(false);

        assertThat(code).contains("class LoginAttemptChildlessRegistrar");
        assertThat(code).contains("NAME = \"login-attempt-childless\"");
        assertThat(code).contains("new ChildlessTarget(NAME, \""
            + TABLE
            + "\", \"id\", \"created_at\", ExpiryColumn.INSTANT,"
            + " List.of(new ChildlessTarget.Child(\"token\", \"family_id\"),"
            + " new ChildlessTarget.Child(\"device\", \"owner_id\")))");
        assertThat(code).contains(JDBC_PURGER).contains(BLOCKING_REGISTRATION);
    }

    @Test
    void shouldGenerateTheReactiveChildlessRegistrarOverTheDatabaseClient() {

        final String code = childless(true);

        assertThat(code).contains(R2DBC_PURGER).contains(REACTIVE_REGISTRATION);
        assertThat(code).doesNotContain(JDBC_PURGER_TYPE);
    }
}

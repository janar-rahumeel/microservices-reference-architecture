/*
 * SPDX-License-Identifier: Apache-2.0
 *
 * Copyright (C) 2026-present Gecko Solutions OÜ
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package ee.geckosolutions.mra.common.platform.feature.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServiceUnavailable;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.time.Duration;
import java.util.ConcurrentModificationException;
import java.util.UUID;
import javax.sql.DataSource;

import ee.geckosolutions.mra.common.platform.feature.TestFeature;
import ee.geckosolutions.mra.common.platform.feature.autoconfigure.FeatureAutoConfiguration;
import ee.geckosolutions.mra.common.test.MockRestClientCustomizer;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.http.client.autoconfigure.service.HttpServiceClientPropertiesAutoConfiguration;
import org.springframework.boot.restclient.RestClientCustomizer;
import org.springframework.boot.restclient.autoconfigure.service.HttpServiceClientAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.client.ExpectedCount;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.util.StringUtils;
import org.togglz.core.activation.UsernameActivationStrategy;
import org.togglz.core.manager.FeatureManager;
import org.togglz.core.repository.FeatureState;
import org.togglz.core.repository.StateRepository;
import org.togglz.core.util.NamedFeature;
import org.togglz.spring.boot.actuate.autoconfigure.TogglzAutoConfiguration;

@ExtendWith(OutputCaptureExtension.class)
class FeatureFlagStateSynchronizerIntegrationTest {

    private static final String FLAGS_URL = "http://feature.test/internal/api/v1/feature-flags";
    private static final String STATES_URL = "http://feature.test/internal/api/v1/feature-flags/states?owner=test-service";
    private static final String ETAG = "\"v1\"";

    private final MockRestClientCustomizer mockRestClientCustomizer = new MockRestClientCustomizer();
    private final MockRestServiceServer mockRestServiceServer = mockRestClientCustomizer.getMockRestServiceServer();
    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withConfiguration(
                    AutoConfigurations.of(
                            FeatureAutoConfiguration.class,
                            TogglzAutoConfiguration.class,
                            HttpServiceClientPropertiesAutoConfiguration.class,
                            HttpServiceClientAutoConfiguration.class))
            .withBean(RestClientCustomizer.class, () -> mockRestClientCustomizer)
            .withPropertyValues(
                    "spring.http.serviceclient.feature.base-url=http://feature.test",
                    "spring.application.name=test-service",
                    "togglz.feature-enums=" + TestFeature.class.getName());

    @AfterEach
    void afterEach() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void testThatStartupRegistersFeaturesAndLoadsStates() {
        // given
        mockRestServiceServer.expect(requestTo(FLAGS_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(
                        content().json(
                                """
                                        { "name": "TEST_ENABLED_BY_DEFAULT", "owner": "test-service", "label": "Enabled by default", "defaultEnabled": true }
                                        """))
                .andRespond(withStatus(HttpStatus.CREATED));
        mockRestServiceServer.expect(requestTo(FLAGS_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(
                        content().json(
                                """
                                        { "name": "TEST_DISABLED_BY_DEFAULT", "owner": "test-service", "label": "Disabled by default", "defaultEnabled": false }
                                        """))
                .andRespond(withStatus(HttpStatus.CONFLICT));
        mockRestServiceServer.expect(requestTo(STATES_URL)).andExpect(method(HttpMethod.GET)).andRespond(withSuccess("""
                [ { "name": "TEST_ENABLED_BY_DEFAULT", "enabled": false } ]
                """, MediaType.APPLICATION_JSON));

        // when
        contextRunner.run(context -> {

            // then
            assertThat(context).hasNotFailed();
            assertThat(context.getBean(FeatureManager.class).isActive(TestFeature.TEST_ENABLED_BY_DEFAULT)).isFalse();
            mockRestServiceServer.verify();
        });
    }

    @Test
    void testThatStartupSucceedsWithDefaultsWhenServerIsUnavailable() {
        // given
        mockRestServiceServer.expect(ExpectedCount.manyTimes(), requestTo(FLAGS_URL)).andRespond(withServiceUnavailable());
        mockRestServiceServer.expect(ExpectedCount.manyTimes(), requestTo(STATES_URL)).andRespond(withServiceUnavailable());

        // when
        contextRunner.run(context -> {

            // then
            assertThat(context).hasNotFailed();
            FeatureManager featureManager = context.getBean(FeatureManager.class);
            assertThat(featureManager.isActive(TestFeature.TEST_ENABLED_BY_DEFAULT)).isTrue();
            assertThat(featureManager.isActive(TestFeature.TEST_DISABLED_BY_DEFAULT)).isFalse();
        });
    }

    @EnumSource(
            value = HttpStatus.class,
            names = { "BAD_REQUEST", "UNAUTHORIZED", "FORBIDDEN", "NOT_FOUND", "UNPROCESSABLE_CONTENT" })
    @ParameterizedTest
    void testThatStartupFailsWhenRegistrationIsRejected(HttpStatus httpStatus) {
        // given
        mockRestServiceServer.expect(ExpectedCount.manyTimes(), requestTo(FLAGS_URL)).andRespond(withStatus(httpStatus));

        // when
        contextRunner.run(context -> {

            // then
            assertThat(context).hasFailed();
            assertThat(context.getStartupFailure())
                    .hasStackTraceContaining(FeatureFlagRegistrationRejectedException.class.getName());
        });
    }

    @EnumSource(
            value = HttpStatus.class,
            names = { "REQUEST_TIMEOUT", "TOO_MANY_REQUESTS", "INTERNAL_SERVER_ERROR", "SERVICE_UNAVAILABLE" })
    @ParameterizedTest
    void testThatRegistrationsAndStatesAreRetriedInTheBackgroundWhenServerBecomesAvailable(HttpStatus httpStatus) {
        // given
        mockRestServiceServer.expect(ExpectedCount.times(TestFeature.values().length), requestTo(FLAGS_URL))
                .andRespond(withStatus(httpStatus));
        mockRestServiceServer.expect(ExpectedCount.once(), requestTo(STATES_URL)).andRespond(withServiceUnavailable());
        mockRestServiceServer.expect(ExpectedCount.times(TestFeature.values().length), requestTo(FLAGS_URL))
                .andRespond(withStatus(HttpStatus.CREATED));
        mockRestServiceServer.expect(ExpectedCount.manyTimes(), requestTo(STATES_URL)).andRespond(withSuccess("""
                [ { "name": "TEST_DISABLED_BY_DEFAULT", "enabled": true } ]
                """, MediaType.APPLICATION_JSON));

        // when
        contextRunner.withPropertyValues("application.feature.client.synchronizer.max-retry-backoff=50ms").run(context -> {

            // then
            assertThat(context).hasNotFailed();
            await().atMost(Duration.ofSeconds(5))
                    .ignoreExceptionsInstanceOf(ConcurrentModificationException.class)
                    .untilAsserted(mockRestServiceServer::verify);
            assertThat(context.getBean(FeatureManager.class).isActive(TestFeature.TEST_DISABLED_BY_DEFAULT)).isTrue();
        });
    }

    @Test
    void testThatActivationStrategiesAreEvaluatedByTogglz() {
        // given
        mockRestServiceServer.expect(ExpectedCount.manyTimes(), requestTo(FLAGS_URL))
                .andRespond(withStatus(HttpStatus.CREATED));
        mockRestServiceServer.expect(requestTo(STATES_URL))
                .andRespond(
                        withSuccess(
                                """
                                        [ { "name": "TEST_DISABLED_BY_DEFAULT", "enabled": true, "strategyId": "%s", "parameters": { "%s": "chuck" } } ]
                                        """
                                        .formatted(UsernameActivationStrategy.ID, UsernameActivationStrategy.PARAM_USERS),
                                MediaType.APPLICATION_JSON));

        // when
        contextRunner.run(context -> {

            // then
            assertThat(context).hasNotFailed();
            FeatureManager featureManager = context.getBean(FeatureManager.class);
            SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("chuck", null, "ROLE_USER"));
            assertThat(featureManager.isActive(TestFeature.TEST_DISABLED_BY_DEFAULT)).isTrue();
            SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("norris", null, "ROLE_USER"));
            assertThat(featureManager.isActive(TestFeature.TEST_DISABLED_BY_DEFAULT)).isFalse();
        });
    }

    @Test
    void testThatFailedRefreshKeepsLastStates() {
        // given
        mockRestServiceServer.expect(ExpectedCount.manyTimes(), requestTo(FLAGS_URL))
                .andRespond(withStatus(HttpStatus.CREATED));
        mockRestServiceServer.expect(ExpectedCount.once(), requestTo(STATES_URL)).andRespond(withSuccess("""
                [ { "name": "TEST_DISABLED_BY_DEFAULT", "enabled": true } ]
                """, MediaType.APPLICATION_JSON));
        mockRestServiceServer.expect(ExpectedCount.manyTimes(), requestTo(STATES_URL)).andRespond(withServiceUnavailable());

        // when
        contextRunner.withPropertyValues("application.feature.client.synchronizer.poll-interval=50ms").run(context -> {

            // then
            assertThat(context).hasNotFailed();
            await().atMost(Duration.ofSeconds(5))
                    .ignoreExceptionsInstanceOf(ConcurrentModificationException.class)
                    .untilAsserted(mockRestServiceServer::verify);
            assertThat(context.getBean(FeatureManager.class).isActive(TestFeature.TEST_DISABLED_BY_DEFAULT)).isTrue();
        });
    }

    @Test
    void testThatRefreshSendsETagAndKeepsStatesOnNotModified() {
        // given
        mockRestServiceServer.expect(ExpectedCount.manyTimes(), requestTo(FLAGS_URL))
                .andRespond(withStatus(HttpStatus.CREATED));
        mockRestServiceServer.expect(ExpectedCount.once(), requestTo(STATES_URL)).andRespond(withSuccess("""
                [ { "name": "TEST_DISABLED_BY_DEFAULT", "enabled": true } ]
                """, MediaType.APPLICATION_JSON).header(HttpHeaders.ETAG, ETAG));
        mockRestServiceServer.expect(ExpectedCount.manyTimes(), requestTo(STATES_URL))
                .andExpect(header(HttpHeaders.IF_NONE_MATCH, ETAG))
                .andRespond(withStatus(HttpStatus.NOT_MODIFIED));

        // when
        contextRunner.withPropertyValues("application.feature.client.synchronizer.poll-interval=50ms").run(context -> {

            // then
            assertThat(context).hasNotFailed();
            await().atMost(Duration.ofSeconds(5))
                    .ignoreExceptionsInstanceOf(ConcurrentModificationException.class)
                    .untilAsserted(mockRestServiceServer::verify);
            assertThat(context.getBean(FeatureManager.class).isActive(TestFeature.TEST_DISABLED_BY_DEFAULT)).isTrue();
        });
    }

    @Test
    void testThatStatesCannotBeChangedLocally() {
        // given
        mockRestServiceServer.expect(ExpectedCount.manyTimes(), requestTo(FLAGS_URL))
                .andRespond(withStatus(HttpStatus.CREATED));
        mockRestServiceServer.expect(ExpectedCount.manyTimes(), requestTo(STATES_URL)).andRespond(withServiceUnavailable());

        // when
        contextRunner.run(context -> {

            // then
            assertThat(context).hasNotFailed();
            FeatureManager featureManager = context.getBean(FeatureManager.class);
            assertThatThrownBy(
                    () -> featureManager.setFeatureState(new FeatureState(TestFeature.TEST_DISABLED_BY_DEFAULT, true)))
                    .isInstanceOf(UnsupportedOperationException.class);
            assertThat(featureManager.isActive(TestFeature.TEST_DISABLED_BY_DEFAULT)).isFalse();
        });
    }

    @Test
    void testThatOnlyChangedStatesAreApplied(CapturedOutput output) {
        // given
        mockRestServiceServer.expect(ExpectedCount.manyTimes(), requestTo(FLAGS_URL))
                .andRespond(withStatus(HttpStatus.CREATED));
        mockRestServiceServer.expect(ExpectedCount.times(3), requestTo(STATES_URL)).andRespond(withSuccess("""
                [ { "name": "TEST_DISABLED_BY_DEFAULT", "enabled": true } ]
                """, MediaType.APPLICATION_JSON));
        mockRestServiceServer.expect(ExpectedCount.manyTimes(), requestTo(STATES_URL))
                .andRespond(
                        withSuccess(
                                """
                                        [ { "name": "TEST_DISABLED_BY_DEFAULT", "enabled": true, "strategyId": "%s", "parameters": { "%s": "chuck" } } ]
                                        """
                                        .formatted(UsernameActivationStrategy.ID, UsernameActivationStrategy.PARAM_USERS),
                                MediaType.APPLICATION_JSON));

        // when
        contextRunner.withPropertyValues("application.feature.client.synchronizer.poll-interval=50ms").run(context -> {

            // then
            assertThat(context).hasNotFailed();
            await().atMost(Duration.ofSeconds(5))
                    .ignoreExceptionsInstanceOf(ConcurrentModificationException.class)
                    .untilAsserted(mockRestServiceServer::verify);
            SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("norris", null, "ROLE_USER"));
            await().atMost(Duration.ofSeconds(5))
                    .untilAsserted(
                            () -> assertThat(
                                    context.getBean(FeatureManager.class).isActive(TestFeature.TEST_DISABLED_BY_DEFAULT))
                                    .isFalse());
            assertThat(StringUtils.countOccurrencesOf(output.getOut(), "Feature flag TEST_DISABLED_BY_DEFAULT changed"))
                    .isEqualTo(2);
        });
    }

    @Test
    void testThatJdbcStoreKeepsStatesAcrossRestartsWhenServerIsUnavailable() {
        // given
        DataSource dataSource = new DriverManagerDataSource(
                "jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1",
                "sa",
                "");
        new JdbcTemplate(dataSource).execute("""
                CREATE TABLE togglz (
                    feature_name    VARCHAR(100) PRIMARY KEY,
                    feature_enabled INTEGER,
                    strategy_id     VARCHAR(200),
                    strategy_params VARCHAR(2000)
                )""");
        ApplicationContextRunner applicationContextRunner = contextRunner.withBean(DataSource.class, () -> dataSource)
                .withPropertyValues("application.feature.client.store=jdbc");
        mockRestServiceServer.expect(ExpectedCount.manyTimes(), requestTo(FLAGS_URL))
                .andRespond(withStatus(HttpStatus.CREATED));
        mockRestServiceServer.expect(ExpectedCount.once(), requestTo(STATES_URL)).andRespond(withSuccess("""
                [ { "name": "TEST_DISABLED_BY_DEFAULT", "enabled": true } ]
                """, MediaType.APPLICATION_JSON));
        mockRestServiceServer.expect(ExpectedCount.manyTimes(), requestTo(STATES_URL)).andRespond(withServiceUnavailable());
        applicationContextRunner.run(context -> assertThat(context).hasNotFailed());

        // when
        applicationContextRunner.run(context -> {

            // then
            assertThat(context).hasNotFailed();
            mockRestServiceServer.verify();
            assertThat(context.getBean(FeatureManager.class).isActive(TestFeature.TEST_DISABLED_BY_DEFAULT)).isTrue();
        });
    }

    @Test
    void testThatStatesOfUnknownFeaturesAreIgnored() {
        // given
        mockRestServiceServer.expect(ExpectedCount.manyTimes(), requestTo(FLAGS_URL))
                .andRespond(withStatus(HttpStatus.CREATED));
        mockRestServiceServer.expect(requestTo(STATES_URL)).andRespond(withSuccess("""
                [ { "name": "OTHER_SERVICE_FEATURE", "enabled": true } ]
                """, MediaType.APPLICATION_JSON));

        // when
        contextRunner.run(context -> {

            // then
            assertThat(context).hasNotFailed();
            mockRestServiceServer.verify();
            assertThat(context.getBean(StateRepository.class).getFeatureState(new NamedFeature("OTHER_SERVICE_FEATURE")))
                    .isNull();
        });
    }

}

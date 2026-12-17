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
package ee.geckosolutions.mra.common.platform.feature.autoconfigure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServiceUnavailable;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.time.Duration;

import ee.geckosolutions.mra.common.platform.feature.TestFeature;
import ee.geckosolutions.mra.common.platform.feature.client.FeatureFlagStateSynchronizer;
import ee.geckosolutions.mra.common.platform.feature.client.RemoteStateRepository;
import ee.geckosolutions.mra.common.test.MockRestClientCustomizer;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.http.client.autoconfigure.service.HttpServiceClientPropertiesAutoConfiguration;
import org.springframework.boot.restclient.RestClientCustomizer;
import org.springframework.boot.restclient.autoconfigure.service.HttpServiceClientAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.ExpectedCount;
import org.springframework.test.web.client.MockRestServiceServer;
import org.togglz.core.activation.UsernameActivationStrategy;
import org.togglz.core.manager.FeatureManager;
import org.togglz.core.repository.StateRepository;
import org.togglz.spring.boot.actuate.autoconfigure.TogglzAutoConfiguration;

class FeatureAutoConfigurationTest {

    private static final String FLAGS_URL = "http://feature.test/internal/api/v1/feature-flags";
    private static final String STATES_URL = "http://feature.test/internal/api/v1/feature-flags/states?owner=test-service";

    private final MockRestClientCustomizer mockRestClientCustomizer = new MockRestClientCustomizer();
    private final MockRestServiceServer server = mockRestClientCustomizer.getMockRestServiceServer();
    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner().withConfiguration(
            AutoConfigurations.of(
                    FeatureAutoConfiguration.class,
                    TogglzAutoConfiguration.class,
                    HttpServiceClientPropertiesAutoConfiguration.class,
                    HttpServiceClientAutoConfiguration.class));
    private final ApplicationContextRunner clientContextRunner = contextRunner
            .withBean(RestClientCustomizer.class, () -> mockRestClientCustomizer)
            .withPropertyValues(
                    "spring.http.serviceclient.feature.base-url=http://feature.test",
                    "spring.application.name=test-service");

    private volatile boolean serverFlagEnabled;

    @Test
    void testThatClientModeIsEnabledByDefault() {
        // given
        givenServerIsUnavailable();

        // when
        clientContextRunner.run(context -> {

            // then
            assertThat(context).hasNotFailed();
            assertThat(context).hasSingleBean(FeatureFlagStateSynchronizer.class);
            assertThat(context).getBean(StateRepository.class).isInstanceOf(RemoteStateRepository.class);
        });
    }

    @Test
    void testThatSynchronizerDoesNotCallServerWhenAutoStartupIsDisabled() {
        // given
        ApplicationContextRunner applicationContextRunner = clientContextRunner
                .withPropertyValues("application.feature.client.synchronizer.auto-startup=false");

        // when
        applicationContextRunner.run(context -> {

            // then
            assertThat(context).hasNotFailed();
            assertThat(context.getBean(FeatureFlagStateSynchronizer.class).isRunning()).isFalse();
            server.verify();
        });
    }

    @Test
    void testThatTogglzRunsStandaloneWhenClientModeIsDisabled() {
        // given
        ApplicationContextRunner applicationContextRunner = contextRunner
                .withPropertyValues("application.feature.client.enabled=false");

        // when
        applicationContextRunner.run(context -> {

            // then
            assertThat(context).hasNotFailed();
            assertThat(context).hasSingleBean(FeatureManager.class);
            assertThat(context).doesNotHaveBean(FeatureFlagStateSynchronizer.class);
        });
    }

    @Test
    void testThatTogglzCacheDoesNotHideSynchronizedStatesInClientMode() {
        // given
        server.expect(ExpectedCount.manyTimes(), requestTo(FLAGS_URL)).andRespond(withStatus(HttpStatus.CREATED));
        server.expect(ExpectedCount.manyTimes(), requestTo(STATES_URL)).andRespond(request -> withSuccess("""
                [ { "name": "TEST_DISABLED_BY_DEFAULT", "enabled": %s } ]
                """.formatted(serverFlagEnabled), MediaType.APPLICATION_JSON).createResponse(request));
        ApplicationContextRunner applicationContextRunner = clientContextRunner.withPropertyValues(
                "togglz.feature-enums=" + TestFeature.class.getName(),
                "togglz.cache.enabled=true",
                "application.feature.client.synchronizer.poll-interval=50ms");

        applicationContextRunner.run(context -> {
            assertThat(context).hasNotFailed();
            FeatureManager featureManager = context.getBean(FeatureManager.class);
            assertThat(featureManager.isActive(TestFeature.TEST_DISABLED_BY_DEFAULT)).isFalse();

            // when
            serverFlagEnabled = true;

            // then
            await().atMost(Duration.ofSeconds(5))
                    .untilAsserted(() -> assertThat(featureManager.isActive(TestFeature.TEST_DISABLED_BY_DEFAULT)).isTrue());
        });
    }

    @Test
    void testThatTogglzCacheCanBeEnabledStandalone() {
        // given
        ApplicationContextRunner applicationContextRunner = contextRunner
                .withPropertyValues("application.feature.client.enabled=false", "togglz.cache.enabled=true");

        // when
        applicationContextRunner.run(context -> {

            // then
            assertThat(context).hasNotFailed();
        });
    }

    @Test
    void testThatClientModeRegistersFeaturesAndLoadsStatesThroughFeatureServiceClient() {
        // given
        server.expect(ExpectedCount.times(TestFeature.values().length), requestTo(FLAGS_URL))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.CREATED));
        server.expect(requestTo(STATES_URL))
                .andExpect(method(HttpMethod.GET))
                .andRespond(
                        withSuccess(
                                """
                                        [
                                          { "name": "TEST_DISABLED_BY_DEFAULT", "enabled": true },
                                          { "name": "TEST_ENABLED_BY_DEFAULT", "enabled": true, "strategyId": "username", "parameters": { "users": "chuck" } }
                                        ]
                                        """,
                                MediaType.APPLICATION_JSON));
        ApplicationContextRunner applicationContextRunner = clientContextRunner
                .withPropertyValues("togglz.feature-enums=" + TestFeature.class.getName());

        // when
        applicationContextRunner.run(context -> {

            // then
            assertThat(context).hasNotFailed();
            FeatureManager featureManager = context.getBean(FeatureManager.class);
            assertThat(featureManager.isActive(TestFeature.TEST_DISABLED_BY_DEFAULT)).isTrue();
            assertThat(featureManager.getFeatureState(TestFeature.TEST_ENABLED_BY_DEFAULT).getStrategyId())
                    .isEqualTo(UsernameActivationStrategy.ID);
            server.verify();
        });
    }

    @Test
    void testThatClientModeEvaluatesFeatureEnumsFromSynchronizedStatesAndDefaults() {
        // given
        givenServerIsUnavailable();
        ApplicationContextRunner applicationContextRunner = clientContextRunner
                .withPropertyValues("togglz.feature-enums=" + TestFeature.class.getName());

        // when
        applicationContextRunner.run(context -> {

            // then
            assertThat(context).hasNotFailed();
            assertThat(context).getBean(StateRepository.class).isInstanceOf(RemoteStateRepository.class);
            FeatureManager featureManager = context.getBean(FeatureManager.class);
            assertThat(featureManager.isActive(TestFeature.TEST_ENABLED_BY_DEFAULT)).isTrue();
            assertThat(featureManager.isActive(TestFeature.TEST_DISABLED_BY_DEFAULT)).isFalse();
            assertThat(featureManager.getFeatures()).containsExactlyInAnyOrder(TestFeature.values());
        });
    }

    private void givenServerIsUnavailable() {
        server.expect(ExpectedCount.manyTimes(), requestTo(FLAGS_URL)).andRespond(withServiceUnavailable());
        server.expect(ExpectedCount.manyTimes(), requestTo(STATES_URL)).andRespond(withServiceUnavailable());
    }

}

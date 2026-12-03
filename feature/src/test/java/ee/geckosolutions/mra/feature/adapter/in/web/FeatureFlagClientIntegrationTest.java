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
package ee.geckosolutions.mra.feature.adapter.in.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import ee.geckosolutions.mra.common.platform.feature.autoconfigure.FeatureAutoConfiguration;
import ee.geckosolutions.mra.common.platform.feature.client.FeatureFlagRegistrationRejectedException;
import ee.geckosolutions.mra.common.platform.feature.client.FeatureServerRestClientBuilderFactory;
import ee.geckosolutions.mra.common.platform.http.SecuredServiceProperties;
import ee.geckosolutions.mra.common.test.TestUtil;
import ee.geckosolutions.mra.feature.test.AbstractWebIntegrationTest;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.restclient.autoconfigure.RestClientBuilderConfigurer;
import org.springframework.boot.restclient.autoconfigure.RestClientSsl;
import org.springframework.boot.test.web.server.LocalManagementPort;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestClient;
import org.togglz.core.Feature;
import org.togglz.core.manager.FeatureManager;

class FeatureFlagClientIntegrationTest extends AbstractWebIntegrationTest {

    @LocalServerPort
    private int serverPort;

    @LocalManagementPort
    private int managementPort;

    private final List<ConfigurableApplicationContext> clients = new ArrayList<>();

    @AfterEach
    void closeClients() {
        clients.forEach(ConfigurableApplicationContext::close);
    }

    @Test
    void testThatClientRegistersFlagsAndReceivesStateChanges() {
        // given
        FeatureManager featureManager = startClient(owner(), RoundTripFeature.class).getBean(FeatureManager.class);
        assertThat(featureManager.isActive(RoundTripFeature.ROUND_TRIP_FLAG)).isFalse();
        assertThat(getFlag(RoundTripFeature.ROUND_TRIP_FLAG).getStatusCode()).isEqualTo(HttpStatus.OK);

        // when
        setEnabled(RoundTripFeature.ROUND_TRIP_FLAG, true);

        // then
        await().untilAsserted(() -> assertThat(featureManager.isActive(RoundTripFeature.ROUND_TRIP_FLAG)).isTrue());

        // when
        setEnabled(RoundTripFeature.ROUND_TRIP_FLAG, false);

        // then
        await().untilAsserted(() -> assertThat(featureManager.isActive(RoundTripFeature.ROUND_TRIP_FLAG)).isFalse());
    }

    @Test
    void testThatRestartedClientKeepsServerStateInsteadOfDefault() {
        // given
        String owner = owner();
        startClient(owner, RestartFeature.class).close();
        setEnabled(RestartFeature.RESTART_FLAG, true);

        // when
        FeatureManager featureManager = startClient(owner, RestartFeature.class).getBean(FeatureManager.class);

        // then
        assertThat(featureManager.isActive(RestartFeature.RESTART_FLAG)).isTrue();
    }

    @Test
    void testThatClientFailsToStartWhenFlagIsOwnedByAnotherService() {
        // given
        startClient(owner(), OwnershipFeature.class);

        // when, then
        assertThatThrownBy(() -> startClient(owner(), OwnershipFeature.class))
                .hasStackTraceContaining(FeatureFlagRegistrationRejectedException.class.getName());
    }

    private ConfigurableApplicationContext startClient(String owner, Class<? extends Feature> featureEnum) {
        ConfigurableApplicationContext client = new SpringApplicationBuilder(FeatureFlagClientConfiguration.class)
                .web(WebApplicationType.NONE)
                .properties(
                        "spring.config.name=feature-flag-client",
                        "spring.application.name=" + owner,
                        "togglz.feature-enums=" + featureEnum.getName(),
                        "application.feature.client.synchronizer.poll-interval=100ms",
                        "feature-service.base-url=http://localhost:" + serverPort,
                        "feature-service.username=feature-test",
                        "feature-service.password=feature-test-secret")
                .run();
        clients.add(client);
        return client;
    }

    private ResponseEntity<String> getFlag(Feature feature) {
        return testRestTemplate.withBasicAuth(SERVER_USERNAME, SERVER_PASSWORD)
                .exchange(actuatorUrl(feature), HttpMethod.GET, TestUtil.jsonHttpEntity(), String.class);
    }

    private void setEnabled(Feature feature, boolean enabled) {
        ResponseEntity<String> responseEntity = testRestTemplate.withBasicAuth(SERVER_USERNAME, SERVER_PASSWORD)
                .exchange(
                        actuatorUrl(feature),
                        HttpMethod.POST,
                        TestUtil.jsonHttpEntity(Map.of("enabled", enabled)),
                        String.class);
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    private String actuatorUrl(Feature feature) {
        return "http://localhost:" + managementPort + "/internal/actuator/togglz/" + feature.name();
    }

    private static String owner() {
        return "client-" + UUID.randomUUID();
    }

    enum RoundTripFeature implements Feature {
        ROUND_TRIP_FLAG
    }

    enum RestartFeature implements Feature {
        RESTART_FLAG
    }

    enum OwnershipFeature implements Feature {
        OWNED_FLAG
    }

    @EnableAutoConfiguration(
            excludeName = {
                    "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration",
                    "org.springframework.boot.liquibase.autoconfigure.LiquibaseAutoConfiguration",
                    "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration",
                    "org.springframework.boot.data.jpa.autoconfigure.DataJpaRepositoriesAutoConfiguration" })
    static class FeatureFlagClientConfiguration {

        @Bean(FeatureAutoConfiguration.FEATURE_SERVICE_REST_CLIENT_BUILDER_BEAN_NAME)
        RestClient.Builder featureServiceRestClientBuilder(
                Environment environment,
                RestClientBuilderConfigurer restClientBuilderConfigurer,
                RestClientSsl restClientSsl) {
            SecuredServiceProperties featureService = new SecuredServiceProperties() {

                @Override
                public String getBaseUrl() {
                    return environment.getRequiredProperty("feature-service.base-url");
                }

                @Override
                public String getUsername() {
                    return environment.getRequiredProperty("feature-service.username");
                }

                @Override
                public String getPassword() {
                    return environment.getRequiredProperty("feature-service.password");
                }

            };
            return FeatureServerRestClientBuilderFactory.create(featureService, restClientBuilderConfigurer, restClientSsl);
        }

    }

}

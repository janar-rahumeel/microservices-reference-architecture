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
package ee.geckosolutions.mra.feature.adapter.in.togglz;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import ee.geckosolutions.mra.common.contract.feature.web.dto.FeatureFlagRegistrationV1Request;
import ee.geckosolutions.mra.common.test.TestUtil;
import ee.geckosolutions.mra.feature.config.persistence.SecurityContextAuditorAware;
import ee.geckosolutions.mra.feature.test.AbstractWebIntegrationTest;
import ee.geckosolutions.mra.feature.test.FeatureAudit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalManagementPort;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.togglz.core.manager.FeatureManager;
import org.togglz.core.util.NamedFeature;

class TogglzActuatorIntegrationTest extends AbstractWebIntegrationTest {

    @LocalManagementPort
    private int managementPort;

    @Autowired
    private JdbcClient jdbcClient;

    @Autowired
    private FeatureManager featureManager;

    @Test
    void testThatFeatureCanBeEnabledAndDisabled() {
        // given
        String name = registerFlag();

        // when
        ResponseEntity<String> enableResponseEntity = setEnabled(name, true);

        // then
        assertThat(enableResponseEntity.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(featureManager.isActive(new NamedFeature(name))).isTrue();
        FeatureAudit featureAudit = FeatureAudit.find(jdbcClient, name);
        assertThat(featureAudit.updatedBy()).isEqualTo(SecurityContextAuditorAware.SYSTEM_USER_ID);
        assertThat(featureAudit.updatedAt()).isAfter(featureAudit.createdAt());

        // when
        ResponseEntity<String> disableResponseEntity = setEnabled(name, false);

        // then
        assertThat(disableResponseEntity.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(featureManager.isActive(new NamedFeature(name))).isFalse();
    }

    @Test
    void testThatFeatureIsListed() {
        // given
        String name = registerFlag();

        // when
        ResponseEntity<String> responseEntity = testRestTemplate.withBasicAuth(SERVER_USERNAME, SERVER_PASSWORD)
                .exchange(actuatorUrl(name), HttpMethod.GET, TestUtil.jsonHttpEntity(), String.class);

        // then
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(responseEntity.getBody()).contains(name);
    }

    @Test
    void testThatActuatorRequiresServerCredentials() {
        // given
        String name = registerFlag();

        // when
        ResponseEntity<String> anonymousResponseEntity = testRestTemplate
                .exchange(actuatorUrl(name), HttpMethod.POST, TestUtil.jsonHttpEntity(Map.of("enabled", true)), String.class);
        ResponseEntity<String> invalidCredentialsResponseEntity = testRestTemplate.withBasicAuth(SERVER_USERNAME, "invalid")
                .exchange(actuatorUrl(name), HttpMethod.POST, TestUtil.jsonHttpEntity(Map.of("enabled", true)), String.class);

        // then
        assertThat(anonymousResponseEntity.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(invalidCredentialsResponseEntity.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(featureManager.isActive(new NamedFeature(name))).isFalse();
    }

    private ResponseEntity<String> setEnabled(String name, boolean enabled) {
        return testRestTemplate.withBasicAuth(SERVER_USERNAME, SERVER_PASSWORD)
                .exchange(
                        actuatorUrl(name),
                        HttpMethod.POST,
                        TestUtil.jsonHttpEntity(Map.of("enabled", enabled)),
                        String.class);
    }

    private String actuatorUrl(String name) {
        return "http://localhost:" + managementPort + "/internal/actuator/togglz/" + name;
    }

    private String registerFlag() {
        String name = "TEST_" + UUID.randomUUID().toString().replace("-", "").toUpperCase(Locale.ROOT);
        String owner = "test-service-" + UUID.randomUUID().toString().replace("-", "");
        ResponseEntity<Void> responseEntity = testRestTemplate.withBasicAuth(SERVER_USERNAME, SERVER_PASSWORD)
                .exchange(
                        "/internal/api/v1/feature-flags",
                        HttpMethod.POST,
                        TestUtil.jsonHttpEntity(FeatureFlagRegistrationV1Request.builder().name(name).owner(owner).build()),
                        Void.class);
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return name;
    }

}

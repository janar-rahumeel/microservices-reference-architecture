/*
 * SPDX-License-Identifier: NONE
 *
 * Copyright (C) 2026-present Gecko Solutions OÜ
 * All rights reserved.
 *
 * This software is the proprietary and confidential property of Gecko Solutions OÜ.
 * Unauthorized copying, redistribution, or modification of this file, in whole or in part,
 * is strictly prohibited without prior written consent from Gecko Solutions OÜ.
 *
 * For licensing information, contact: licensing@geckosolutions.ee
 */
package ee.geckosolutions.mra.common.platform.observation.ecs;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.function.Predicate;
import javax.crypto.SecretKey;

import ee.geckosolutions.mra.common.test.TestJwtUtil;

import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.bootstrap.DefaultBootstrapContext;
import org.springframework.boot.context.event.ApplicationEnvironmentPreparedEvent;
import org.springframework.boot.context.logging.LoggingApplicationListener;
import org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.logging.LoggingSystem;
import org.springframework.boot.rabbitmq.autoconfigure.RabbitAutoConfiguration;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.oidc.StandardClaimNames;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@ExtendWith(OutputCaptureExtension.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class EcsLoggingContextSecurityIntegrationTest {

    private static final String TEST_LOGGING_PROPERTIES = "testLoggingProperties";
    private static final String SUBJECT = "04f47c28-9097-455e-806c-1ebc6a6295ed";
    private static final String USERNAME = "test";
    private static final String SYNC_PATH = "/api/v1/sync";
    private static final String ASYNC_PATH = "/api/v1/async";

    @Autowired
    private ConfigurableEnvironment configurableEnvironment;

    @Autowired
    private TestRestTemplate testRestTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeEach
    void beforeEach() {
        configurableEnvironment.getPropertySources()
                .addFirst(new MapPropertySource(TEST_LOGGING_PROPERTIES, Map.of("logging.structured.format.console", "ecs")));
        resetLoggingSystem(configurableEnvironment);
    }

    @AfterEach
    void afterEach() {
        configurableEnvironment.getPropertySources()
                .addFirst(new MapPropertySource(TEST_LOGGING_PROPERTIES, Map.of("logging.structured.format.console", "")));
        resetLoggingSystem(configurableEnvironment);
    }

    private static void resetLoggingSystem(ConfigurableEnvironment environment) {
        LoggingSystem loggingSystem = LoggingSystem.get(Thread.currentThread().getContextClassLoader());
        loggingSystem.cleanUp();
        loggingSystem.beforeInitialize();

        LoggingApplicationListener listener = new LoggingApplicationListener();
        listener.onApplicationEvent(
                new ApplicationEnvironmentPreparedEvent(
                        new DefaultBootstrapContext(),
                        new SpringApplication(TestApplication.class),
                        new String[0],
                        environment));
    }

    @Test
    void shouldLogAuthenticatedUserAndTracingContextOnSyncAndAsyncRequests(CapturedOutput capturedOutput) {
        // given
        HttpHeaders httpHeaders = new HttpHeaders();
        httpHeaders.setBearerAuth(TestJwtUtil.getToken());
        HttpEntity<String> httpEntity = new HttpEntity<>(httpHeaders);

        // when
        ResponseEntity<String> syncResponse = testRestTemplate.exchange(SYNC_PATH, HttpMethod.GET, httpEntity, String.class);
        ResponseEntity<String> asyncResponse = testRestTemplate.exchange(ASYNC_PATH, HttpMethod.GET, httpEntity, String.class);

        // then
        assertThat(syncResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(syncResponse.getBody()).isEqualTo("ok");
        assertThat(asyncResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(asyncResponse.getBody()).isEqualTo("ok");

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> {
            List<JsonNode> logs = parseJsonLogs(capturedOutput);
            assertRequestLogging(logs, SYNC_PATH, "controller sync");
            assertRequestLogging(logs, ASYNC_PATH, "controller async");
        });
    }

    private List<JsonNode> parseJsonLogs(CapturedOutput capturedOutput) {
        return capturedOutput.getAll().lines().filter(line -> line.startsWith("{")).map(this::parseJson).toList();
    }

    private JsonNode parseJson(String logLine) {
        try {
            return objectMapper.readTree(logLine);
        } catch (JacksonException e) {
            throw new AssertionError("Invalid JSON log output: " + logLine, e);
        }
    }

    private void assertRequestLogging(List<JsonNode> logs, String path, String controllerMessage) {
        JsonNode requestLog = findSingleLogByLog(logs, log -> isRequestLogForPath(log, path));
        assertEcsStructure(requestLog);

        String traceId = requestLog.path("trace").path("id").asString();
        JsonNode controllerLog = findSingleLog(
                logs.stream().filter(log -> log.path("trace").path("id").asString().equals(traceId)).toList(),
                message -> message.equals(controllerMessage));
        assertEcsStructure(controllerLog);

        JsonNode responseLog = findSingleLogByLog(logs, log -> isResponseLogForTrace(log, traceId));
        assertEcsStructure(responseLog);
        assertThat(responseLog.path("http").path("response").path("status_code").asInt()).isEqualTo(200);

        JsonNode responseSpan = assertNestedId(responseLog, "span");
        JsonNode controllerSpan = assertNestedId(controllerLog, "span");
        assertThat(responseSpan.path("id").asString()).isEqualTo(controllerSpan.path("id").asString());
    }

    private boolean isRequestLogForPath(JsonNode log, String path) {
        return log.path("event").path("action").asString().equals("http-request")
                && log.path("url").path("path").asString().equals(path);
    }

    private boolean isResponseLogForTrace(JsonNode log, String traceId) {
        return log.path("event").path("action").asString().equals("http-response")
                && log.path("trace").path("id").asString().equals(traceId);
    }

    private void assertEcsStructure(JsonNode log) {
        assertThat(log.isObject()).isTrue();
        assertThat(log.has("traceId")).isFalse();
        assertThat(log.has("spanId")).isFalse();
        assertNestedId(log, "trace");
        assertNestedId(log, "span");
        assertThat(log.path("user").path("id").asString()).isEqualTo(SUBJECT);
        assertThat(log.path("user").path("name").asString()).isEqualTo(USERNAME);
        assertThat(log.path("user").path("roles").isArray()).isTrue();
        assertThat(log.path("user").path("roles").valueStream().map(JsonNode::asString).toList()).containsExactly("USER");
    }

    private JsonNode assertNestedId(JsonNode log, String objectName) {
        JsonNode object = log.path(objectName);
        assertThat(object.isObject()).as("Expected '%s' to be a JSON object", objectName).isTrue();
        assertThat(object.path("id").isString()).as("Expected '%s.id' to be a string", objectName).isTrue();
        assertThat(object.path("id").asString()).as("Expected '%s.id' to be non-empty", objectName).isNotBlank();
        return object;
    }

    private JsonNode findSingleLog(List<JsonNode> logs, Predicate<String> messagePredicate) {
        List<JsonNode> matchingLogs = logs.stream()
                .filter(log -> messagePredicate.test(log.path("message").asString("")))
                .toList();
        assertThat(matchingLogs).as("Expected exactly one matching log").hasSize(1);
        return matchingLogs.getFirst();
    }

    private JsonNode findSingleLogByLog(List<JsonNode> logs, Predicate<JsonNode> logPredicate) {
        List<JsonNode> matchingLogs = logs.stream().filter(logPredicate).toList();
        assertThat(matchingLogs).as("Expected exactly one matching log").hasSize(1);
        return matchingLogs.getFirst();
    }

    @Configuration(proxyBeanMethods = false)
    @SpringBootConfiguration
    @EnableAutoConfiguration(
            exclude = { DataSourceAutoConfiguration.class, HibernateJpaAutoConfiguration.class, RabbitAutoConfiguration.class })
    static class TestApplication {

        @Bean
        JwtDecoder jwtDecoder() {
            SecretKey secretKey = TestJwtUtil.resolveJwtSecretKey();
            return NimbusJwtDecoder.withSecretKey(secretKey).macAlgorithm(MacAlgorithm.HS256).build();
        }

        @Bean
        JwtAuthenticationConverter jwtAuthenticationConverter() {
            JwtAuthenticationConverter jwtAuthenticationConverter = new JwtAuthenticationConverter();
            jwtAuthenticationConverter.setJwtPrincipalConverter(
                    jwt -> new DefaultOAuth2User(
                            Set.of(new SimpleGrantedAuthority("ROLE_USER")),
                            jwt.getClaims(),
                            StandardClaimNames.PREFERRED_USERNAME));
            return jwtAuthenticationConverter;
        }

        @Bean
        SecurityFilterChain securityFilterChain(HttpSecurity httpSecurity) {
            return httpSecurity.csrf(AbstractHttpConfigurer::disable)
                    .authorizeHttpRequests(registry -> registry.anyRequest().authenticated())
                    .oauth2ResourceServer(configurer -> configurer.jwt(Customizer.withDefaults()))
                    .build();
        }

        @Bean
        TestController testController() {
            return new TestController();
        }

    }

    @Slf4j
    @RestController
    static class TestController {

        @GetMapping(SYNC_PATH)
        String sync() {
            log.info("controller sync");
            return "ok";
        }

        @GetMapping(ASYNC_PATH)
        Callable<String> async() {
            return () -> {
                log.info("controller async");
                return "ok";
            };
        }

    }

}

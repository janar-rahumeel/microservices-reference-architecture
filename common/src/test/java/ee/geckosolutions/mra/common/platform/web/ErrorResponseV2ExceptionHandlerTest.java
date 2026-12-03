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
package ee.geckosolutions.mra.common.platform.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

class ErrorResponseV2ExceptionHandlerTest {

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        mockMvc = MockMvcBuilders.standaloneSetup(new TestController())
                .setControllerAdvice(new ErrorResponseV2ExceptionHandler())
                .setValidator(validator)
                .build();
    }

    @Test
    void testThatInvalidRequestBodyHasFieldErrors() throws Exception {
        // given
        // when
        // then
        mockMvc.perform(post("/test").contentType(MediaType.APPLICATION_JSON).content("{\"name\": \" \", \"code\": \"x\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("general.technical.field-validation"))
                .andExpect(jsonPath("$.fieldErrors.length()").value(2))
                .andExpect(jsonPath("$.fieldErrors[?(@.field == 'name')].code").value("validation.not-blank"))
                .andExpect(jsonPath("$.fieldErrors[?(@.field == 'name')].parameters").doesNotExist())
                .andExpect(jsonPath("$.fieldErrors[?(@.field == 'code')].code").value("validation.size"))
                .andExpect(jsonPath("$.fieldErrors[?(@.field == 'code')].parameters.min").value(2))
                .andExpect(jsonPath("$.fieldErrors[?(@.field == 'code')].parameters.max").value(5));
    }

    @Test
    void testThatInvalidRequestParameterHasNoFieldErrors() throws Exception {
        // given
        // when
        // then
        mockMvc.perform(get("/test").param("q", ""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("general.technical.field-validation"))
                .andExpect(jsonPath("$.fieldErrors").doesNotExist());
    }

    @Test
    void testThatOnlyRequestBodyHasFieldErrorsWhenRequestParameterIsInvalidToo() throws Exception {
        // given
        // when
        // then
        mockMvc.perform(
                put("/test").param("q", "")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \" \", \"code\": \"abc\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("general.technical.field-validation"))
                .andExpect(jsonPath("$.fieldErrors.length()").value(1))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("name"))
                .andExpect(jsonPath("$.fieldErrors[0].code").value("validation.not-blank"));
    }

    @RequestMapping("/test")
    @ErrorResponseV2Api
    static class TestController {

        @GetMapping
        ResponseEntity<Void> get(@RequestParam("q") @NotBlank String query) {
            return ResponseEntity.ok().build();
        }

        @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
        ResponseEntity<Void> post(@Valid @RequestBody TestRequest request) {
            return ResponseEntity.ok().build();
        }

        @PutMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
        ResponseEntity<Void> put(@RequestParam("q") @NotBlank String query, @Valid @RequestBody TestRequest request) {
            return ResponseEntity.ok().build();
        }

    }

    record TestRequest(@NotBlank String name, @Size(min = 2, max = 5) String code) {
    }

}

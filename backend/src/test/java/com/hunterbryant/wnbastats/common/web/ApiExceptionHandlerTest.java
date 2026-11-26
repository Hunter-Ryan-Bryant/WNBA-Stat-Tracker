package com.hunterbryant.wnbastats.common.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@WebMvcTest(controllers = ApiExceptionHandlerTest.ProbeController.class)
@Import({ApiExceptionHandler.class, ApiExceptionHandlerTest.ProbeController.class})
class ApiExceptionHandlerTest {

    @RestController
    static class ProbeController {

        @GetMapping("/probe/players/{slug}")
        String player(@PathVariable String slug) {
            throw new NotFoundException("player", slug);
        }

        @GetMapping("/probe/page")
        String page(@RequestParam int size) {
            return "size=" + size;
        }
    }

    @Autowired
    MockMvcTester mvc;

    @Test
    void notFoundIsRenderedAsProblemDetail() {
        assertThat(mvc.get().uri("/probe/players/nobody"))
                .hasStatus(HttpStatus.NOT_FOUND)
                .hasContentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson()
                .satisfies(json -> {
                    assertThat(json).extractingPath("$.status").isEqualTo(404);
                    assertThat(json).extractingPath("$.type").isEqualTo("/problems/not-found");
                    assertThat(json).extractingPath("$.detail").isEqualTo("Player 'nobody' was not found");
                    assertThat(json).extractingPath("$.resource").isEqualTo("player");
                    assertThat(json).extractingPath("$.key").isEqualTo("nobody");
                    assertThat(json).extractingPath("$.instance").isEqualTo("/probe/players/nobody");
                });
    }

    @Test
    void frameworkErrorsAreAlsoProblemDetails() {
        assertThat(mvc.get().uri("/probe/page").param("size", "lots"))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .hasContentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson()
                .extractingPath("$.status").isEqualTo(400);
    }
}

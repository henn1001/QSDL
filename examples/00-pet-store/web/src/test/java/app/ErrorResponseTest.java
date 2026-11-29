package app;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import app.shared.constants.ErrorCode;
import app.shared.constants.PetStatus;
import app.shared.exception.AppException;
import app.shared.exception.AppExceptionUtil;
import app.shared.util.JsonUtil;
import app.shared.util.Validator;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.web.servlet.ServletRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
            "management.server.port=0",
            "logging.structured.format.console=ecs",
            "logging.level.app.shared.exception.GlobalExceptionHandler=DEBUG"
        })
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
@Import({ErrorResponseTest.Failures.class, ErrorResponseTest.ServletConfig.class})
class ErrorResponseTest {

    private static final String MARKER = "synthetic-diagnostic-marker";

    @Autowired MockMvc mvc;
    @Autowired app.shared.exception.GlobalExceptionHandler exceptionHandler;
    @LocalServerPort int port;

    private static tools.jackson.databind.JsonNode event(CapturedOutput output, int start) {
        var mapper = new tools.jackson.databind.json.JsonMapper();
        return output.getAll().substring(start).lines().filter(line -> line.startsWith("{"))
                .map(mapper::readTree)
                .filter(node -> node.has("http") && node.path("log").path("logger").asString().endsWith("GlobalExceptionHandler"))
                .findFirst().orElseThrow();
    }

    private static void assertClientEvent(tools.jackson.databind.JsonNode event, String level, int status, String cause) {
        assertThat(event.path("log").path("level").asString()).isEqualTo(level);
        assertThat(event.path("http").path("status").asInt()).isEqualTo(status);
        assertThat(event.path("message").asString()).startsWith("Handled exception: ");
        assertThat(event.has("error")).isFalse();
        var diagnostics = event.path("diagnostics");
        assertThat(diagnostics.path("response").path("details").isArray()).isTrue();
        assertThat(diagnostics.has("application")).isFalse();
        assertThat(diagnostics.path("cause").asString(null)).isEqualTo(cause);
        assertThat(event.toString()).doesNotContain(MARKER);
    }

    @Test
    void committedMvcResponseIsNotLoggedAsAnErrorBody(CapturedOutput output) throws Exception {
        int start = output.getAll().length();
        var request = new org.springframework.mock.web.MockHttpServletRequest("POST", "/committed");
        var response = new org.springframework.mock.web.MockHttpServletResponse();
        response.setCommitted(true);
        var webRequest = new org.springframework.web.context.request.ServletWebRequest(request, response);
        var ex = new org.springframework.web.HttpRequestMethodNotSupportedException("POST");

        assertThat(exceptionHandler.handleException(ex, webRequest)).isNull();
        var event = event(output, start);
        assertThat(event.path("http").path("status").asInt()).isEqualTo(405);
        assertThat(event.path("diagnostics").has("response")).isFalse();
    }

    @Test
    void retainsCauseWithNullMessageAndPassesThroughApplicationException() {
        var cause = new IOException();
        assertThatThrownBy(() -> AppExceptionUtil.request(ignored -> { throw cause; }))
                .isInstanceOf(AppException.class).hasCause(cause);
        assertThatThrownBy(() -> AppExceptionUtil.request(ignored -> { throw cause; }, ErrorCode.BAD_REQUEST))
                .isInstanceOfSatisfying(AppException.class,
                        ex -> assertException(ex, ErrorCode.BAD_REQUEST, List.of(), cause));
        assertThatThrownBy(() -> AppExceptionUtil.request(
                        ignored -> { throw cause; }, ErrorCode.BAD_REQUEST, "Explicit detail"))
                .isInstanceOfSatisfying(AppException.class,
                        ex -> assertException(ex, ErrorCode.BAD_REQUEST, List.of("Explicit detail"), cause));
        assertThatThrownBy(() -> AppExceptionUtil.request(
                        () -> { throw cause; }, ErrorCode.INTERNAL_SERVER_ERROR, "Server context"))
                .isInstanceOfSatisfying(AppException.class,
                        ex -> assertException(ex, ErrorCode.INTERNAL_SERVER_ERROR, List.of("Server context"), cause));
        assertThat(AppExceptionUtil.request(() -> "result")).isEqualTo("result");
        var existing = new AppException(ErrorCode.BAD_REQUEST);
        assertThatThrownBy(() -> AppExceptionUtil.request(() -> { throw existing; }))
                .isSameAs(existing);
    }

    @Test
    void unexpectedAndWrappedFailuresShareGenericResponse(CapturedOutput output) throws Exception {
        for (String kind : new String[]{"unexpected", "wrapped", "server-details"}) {
            int logStart = output.getAll().length();
            var result = mvc.perform(get("/test-failure/" + kind))
                    .andExpect(status().isInternalServerError())
                    .andExpect(jsonPath("$.code").value("500"))
                    .andExpect(jsonPath("$.message").value("Internal Server Error"))
                    .andExpect(jsonPath("$.details").isEmpty())
                    .andExpect(outcome -> assertThat(outcome.getResponse().getContentAsString())
                            .doesNotContain(MARKER, "IllegalStateException", "AppException", "ErrorResponseTest", "origin"))
                    .andReturn();
            var event = event(output, logStart);
            var diagnostics = event.path("diagnostics");
            assertThat(event.path("log").path("level").asString()).isEqualTo("ERROR");
            assertThat(event.path("http").path("status").asInt()).isEqualTo(500);
            assertThat(diagnostics.path("origin").asString())
                    .startsWith("app.ErrorResponseTest$Failures.fail(ErrorResponseTest.java:");
            assertThat(diagnostics.path("response")).isEqualTo(new tools.jackson.databind.json.JsonMapper()
                    .readTree(result.getResponse().getContentAsString()));
            assertThat(event.path("error").path("stack_trace").asString())
                    .contains("at app.ErrorResponseTest$Failures.fail");
            if (kind.equals("unexpected")) {
                assertThat(event.path("message").asString()).isEqualTo("Unhandled exception: java.lang.IllegalStateException");
                assertThat(diagnostics.has("application")).isFalse();
            } else {
                assertThat(event.path("message").asString()).isEqualTo("Handled exception: Internal Server Error");
                assertThat(diagnostics.path("application").path("code").asString()).isEqualTo("500");
                assertThat(diagnostics.path("application").path("message").asString()).isEqualTo("Internal Server Error");
                assertThat(diagnostics.path("application").path("details").isArray()).isTrue();
                if (kind.equals("server-details")) {
                    assertThat(diagnostics.path("application").path("details").get(0).asString()).isEqualTo(MARKER);
                }
            }
        }
    }

    @Test
    void mappedClientErrorLogsStructuredContextWithoutStackTrace(CapturedOutput output) throws Exception {
        int logStart = output.getAll().length();
        mvc.perform(get("/test-failure/mapped"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("400"))
                .andExpect(jsonPath("$.message").value("Bad Request"))
                .andExpect(jsonPath("$.details").isEmpty())
                .andExpect(result -> assertThat(result.getResponse().getContentAsString())
                        .doesNotContain(MARKER, "IOException", "ErrorResponseTest", "origin"));
        assertClientEvent(event(output, logStart), "DEBUG", 400, "java.io.IOException");

        logStart = output.getAll().length();
        mvc.perform(get("/test-failure/runtime-in-client-wrapper"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("1001"))
                .andExpect(jsonPath("$.message").value("Entity already added"))
                .andExpect(jsonPath("$.details").isEmpty())
                .andExpect(result -> assertThat(result.getResponse().getContentAsString())
                        .doesNotContain(MARKER, "IllegalStateException", "ErrorResponseTest", "origin"));
        assertClientEvent(event(output, logStart), "DEBUG", 400, "java.lang.IllegalStateException");

        logStart = output.getAll().length();
        mvc.perform(get("/test-failure/missing"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("1000"))
                .andExpect(jsonPath("$.message").value("Entity not found"))
                .andExpect(jsonPath("$.details[0]").value("Public detail"))
                .andExpect(result -> assertThat(result.getResponse().getContentAsString())
                        .doesNotContain("ErrorResponseTest", "origin"));
        assertClientEvent(event(output, logStart), "DEBUG", 404, null);

        logStart = output.getAll().length();
        mvc.perform(get("/test-failure/forbidden"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("403"))
                .andExpect(jsonPath("$.message").value("Forbidden"))
                .andExpect(jsonPath("$.details[0]").value("Not allowed"))
                .andExpect(result -> assertThat(result.getResponse().getContentAsString())
                        .doesNotContain("ErrorResponseTest", "origin"));
        assertClientEvent(event(output, logStart), "WARN", 403, null);
    }

    @Test
    void unreadableBodiesDoNotEchoRejectedInput() throws Exception {
        assertUnreadableBody("{" + MARKER, "Unreadable request body.");
        assertUnreadableBody("{\"name\":\"Pet\",\"status\":\"" + MARKER + "\"}",
                "status: Invalid value. Valid values are: AVAILABLE, PENDING, SOLD");
        assertUnreadableBody("{\"name\":{\"nested\":1}}", "name: Invalid value.");
    }

    private void assertUnreadableBody(String body, String detail) throws Exception {
        mvc.perform(post("/api/v1/pets").contentType("application/json").content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details[0]").value(detail))
                .andExpect(result -> assertThat(result.getResponse().getContentAsString())
                        .doesNotContain(MARKER, "Jackson", "InvalidFormatException", "MismatchedInputException",
                                "java.lang", "PetRequest", "nested"));
    }

    @Test
    void filterBindingFailureDoesNotEchoRejectedInput() throws Exception {
        mvc.perform(get("/api/v1/pets/search").param("status", MARKER))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details[0]").value("status: Invalid value."))
                .andExpect(result -> assertThat(result.getResponse().getContentAsString()).doesNotContain(MARKER));
    }

    @Test
    void validatorRejectsEnumWithoutEchoingInput(CapturedOutput output) throws Exception {
        Validator.validateEnum("status", "AVAILABLE", PetStatus.class);
        mvc.perform(get("/test-failure/validator"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details[0]")
                        .value("Invalid value for 'status'. Valid values are: AVAILABLE, PENDING, SOLD"))
                .andExpect(result -> assertThat(result.getResponse().getContentAsString()).doesNotContain(MARKER));
        assertThat(output.getAll()).doesNotContain(MARKER);
    }

    @Test
    void utilityGuardsAndEntityHelpersKeepTheirPublicContract() {
        AppExceptionUtil.isTrue(true);
        AppExceptionUtil.isTrue(true, "Public detail");
        AppExceptionUtil.isTrue(true, ErrorCode.ENTITY_NOT_FOUND);
        AppExceptionUtil.isTrue(true, ErrorCode.FORBIDDEN, "Not allowed");
        assertThatThrownBy(() -> AppExceptionUtil.isTrue(false)).isInstanceOfSatisfying(AppException.class,
                ex -> assertException(ex, ErrorCode.BAD_REQUEST, List.of(), null));
        assertThatThrownBy(() -> AppExceptionUtil.isTrue(false, "Public detail")).isInstanceOfSatisfying(
                AppException.class, ex -> assertException(ex, ErrorCode.BAD_REQUEST, List.of("Public detail"), null));
        assertThatThrownBy(() -> AppExceptionUtil.isTrue(false, ErrorCode.ENTITY_NOT_FOUND)).isInstanceOfSatisfying(
                AppException.class, ex -> assertException(ex, ErrorCode.ENTITY_NOT_FOUND, List.of(), null));
        assertThatThrownBy(() -> AppExceptionUtil.isTrue(false, ErrorCode.FORBIDDEN, "Not allowed"))
                .isInstanceOfSatisfying(
                        AppException.class, ex -> assertException(ex, ErrorCode.FORBIDDEN, List.of("Not allowed"), null));
        assertException(AppExceptionUtil.entityNotFound(PetStatus.class, 7L), ErrorCode.ENTITY_NOT_FOUND,
                List.of("No PetStatus entity with id 7 exists!"), null);
        assertException(AppExceptionUtil.entityAlreadyAdded(PetStatus.class, 7L), ErrorCode.ENTITY_ALREADY_ADDED,
                List.of("Entity PetStatus with id 7 already added!"), null);
        assertException(AppExceptionUtil.entityNotAttached(PetStatus.class, 7L), ErrorCode.ENTITY_NOT_ATTACHED,
                List.of("Entity PetStatus with id 7 not attached!"), null);
    }

    @Test
    void constructorsKeepPublicDetailsSeparateFromCause() {
        var code = ErrorCode.BAD_REQUEST;
        var cause = new IllegalStateException(MARKER);
        var details = new ArrayList<>(List.of("Public detail"));
        var withList = new AppException(code, details);
        details.clear();
        assertException(withList, code, List.of("Public detail"), null);
        assertException(new AppException(code), code, List.of(), null);
        assertException(new AppException(code, "Public detail"), code, List.of("Public detail"), null);
        assertException(new AppException(code, cause), code, List.of(), cause);
        assertException(new AppException(code, "Public detail", cause), code, List.of("Public detail"), cause);
        assertException(new AppException(code, (List<String>) null, cause), code, List.of(), cause);
        assertException(new AppException(code, (String) null, cause), code, List.of(), cause);
        assertException(new AppException(code, (String) null), code, List.of(), null);
    }

    private static void assertException(AppException ex, ErrorCode code, List<String> details, Throwable cause) {
        assertThat(ex.code()).isEqualTo(code);
        assertThat(ex.details()).isEqualTo(details);
        assertThat(ex.getCause()).isSameAs(cause);
    }

    @Test
    void validationStillNamesRequiredField() throws Exception {
        mvc.perform(post("/api/v1/pets").contentType("application/json").content("{\"status\":\"AVAILABLE\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details[0]").value(containsString("name:")));
    }

    @Test
    void frameworkErrorsPreserveStatusAndHeaders(CapturedOutput output) throws Exception {
        int logStart = output.getAll().length();
        mvc.perform(post("/test-failure/unexpected"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(header().string("Allow", containsString("GET")))
                .andExpect(jsonPath("$.details").isEmpty());
        assertClientEvent(event(output, logStart), "WARN", 405, null);

        logStart = output.getAll().length();
        mvc.perform(get("/api/no-such-route"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.details").isEmpty())
                .andExpect(result -> assertThat(result.getResponse().getContentAsString())
                        .doesNotContain("NoResourceFoundException", "No static resource"));
        assertClientEvent(event(output, logStart), "DEBUG", 404, null);
    }

    @Test
    void servletFallbackOmitsDiagnosticsEvenWhenRequested() throws Exception {
        try (var client = HttpClient.newHttpClient()) {
            for (String query : new String[]{"", "?message=true&trace=true&errors=true&exception=true"}) {
                var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/servlet-failure" + query))
                        .header("Accept", "application/json").build();
                var response = client.send(request, HttpResponse.BodyHandlers.ofString());
                assertThat(response.statusCode()).isEqualTo(500);
                assertThat(JsonUtil.mapFromJson(response.body()))
                        .containsEntry("status", 500).doesNotContainKeys("exception", "message", "trace", "errors");
                assertThat(response.body()).doesNotContain(MARKER, "ServletException");
            }
        }
    }

    @RestController
    static class Failures {
        @GetMapping("/test-failure/{kind}")
        Object fail(@PathVariable String kind) {
            var cause = new IllegalStateException(MARKER);
            return switch (kind) {
                case "wrapped" -> AppExceptionUtil.request(() -> { throw new IOException(MARKER); });
                case "mapped" -> AppExceptionUtil.request(() -> { throw new IOException(MARKER); }, ErrorCode.BAD_REQUEST);
                case "runtime-in-client-wrapper" -> {
                    AppExceptionUtil.request(ignored -> { throw cause; }, ErrorCode.ENTITY_ALREADY_ADDED);
                    yield null;
                }
                case "server-details" -> throw new AppException(ErrorCode.INTERNAL_SERVER_ERROR, MARKER);
                case "validator" -> {
                    Validator.validateEnum("status", MARKER, PetStatus.class);
                    yield null;
                }
                case "missing" -> throw new AppException(ErrorCode.ENTITY_NOT_FOUND, "Public detail");
                case "forbidden" -> throw new AppException(ErrorCode.FORBIDDEN, "Not allowed");
                default -> throw cause;
            };
        }
    }

    @TestConfiguration
    static class ServletConfig {
        @Bean
        ServletRegistrationBean<HttpServlet> failingServlet() {
            return new ServletRegistrationBean<>(new HttpServlet() {
                @Override
                protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException {
                    throw new ServletException(MARKER);
                }
            }, "/servlet-failure");
        }
    }
}

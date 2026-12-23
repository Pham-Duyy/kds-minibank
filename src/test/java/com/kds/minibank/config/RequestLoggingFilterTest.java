package com.kds.minibank.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.servlet.FilterChain;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

@ExtendWith(OutputCaptureExtension.class)
class RequestLoggingFilterTest {

    final RequestLoggingFilter filter = new RequestLoggingFilter();

    @Test
    void logsStatusSetByTheChain_withoutQueryHeadersOrBody(CapturedOutput output) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/customers");
        request.setQueryString("name=bi-mat");
        request.addHeader("Authorization", "Bearer bi-mat");
        request.setContent("bi-mat".getBytes());

        filter.doFilter(request, new MockHttpServletResponse(),
                (req, res) -> ((MockHttpServletResponse) res).setStatus(404));

        assertThat(lines(output)).singleElement().asString()
                .containsPattern("user=anonymous GET /customers status=404 time=\\d+ms$");
        assertThat(output.getAll()).doesNotContain("bi-mat");
    }

    @Test
    void encodedNewLineInPath_cannotForgeALogLine(CapturedOutput output) throws Exception {
        filter.doFilter(new MockHttpServletRequest("GET", "/a%0Auser=1%20GET%20/gia"),
                new MockHttpServletResponse(), (req, res) -> { });

        assertThat(lines(output)).singleElement().asString().contains("GET /a%0Auser=1%20GET%20/gia status=200");
    }

    @Test
    void escapingException_isLoggedAs500AndRethrown(CapturedOutput output) {
        IllegalStateException failure = new IllegalStateException("hong");
        FilterChain broken = (req, res) -> {
            throw failure;
        };

        assertThatThrownBy(() -> filter.doFilter(
                new MockHttpServletRequest("GET", "/loi"), new MockHttpServletResponse(), broken)).isSameAs(failure);

        assertThat(lines(output)).singleElement().asString().contains("GET /loi status=500");
    }

    private static List<String> lines(CapturedOutput output) {
        return output.getAll().lines().filter(line -> line.contains("status=")).toList();
    }
}

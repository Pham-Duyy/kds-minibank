package com.kds.minibank;

import static org.assertj.core.api.Assertions.assertThat;

import com.kds.minibank.exception.ErrorCode;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.TreeSet;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;

/** Trang tinh va header bao mat, goi qua HTTP that vi MockMvc khong chuyen tiep "/" sang index.html. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
class WebUiTest {

    private static final Path STATIC = Path.of("src/main/resources/static");

    @LocalServerPort
    int port;

    final HttpClient client = HttpClient.newHttpClient();

    @ParameterizedTest
    @ValueSource(strings = {"/", "/index.html"})
    void pageOpensWithoutLogin(String path) throws Exception {
        HttpResponse<String> response = send("GET", path);

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(header(response, "Content-Type")).startsWith("text/html");
        assertThat(response.body()).contains("/ui/app.js");
    }

    /** Trinh duyet khong chay module neu sai kieu noi dung, vi co nosniff. */
    @ParameterizedTest
    @ValueSource(strings = {"app.js|text/javascript", "api.js|text/javascript", "messages.js|text/javascript",
            "dom.js|text/javascript", "view.js|text/javascript", "money-order.js|text/javascript",
            "history.js|text/javascript", "customer.js|text/javascript", "staff.js|text/javascript",
            "icons.js|text/javascript", "chart.js|text/javascript", "report.js|text/javascript", "recipients.js|text/javascript",
            "account-card.js|text/javascript", "style.css|text/css", "favicon.svg|image/svg+xml",
            "fonts/inter-latin.woff2|font/woff2", "fonts/inter-vietnamese.woff2|font/woff2"})
    void assetsOpenWithoutLogin(String asset) throws Exception {
        String[] parts = asset.split("\\|");
        HttpResponse<String> response = send("GET", "/ui/" + parts[0]);

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(header(response, "Content-Type")).startsWith(parts[1]);
        assertThat(header(response, "X-Content-Type-Options")).isEqualTo("nosniff");
    }

    @ParameterizedTest
    @ValueSource(strings = {"/", "/ui/app.js", "/accounts"})
    void onlyOwnScriptsAreAllowed(String path) throws Exception {
        HttpResponse<String> response = send("GET", path);

        assertThat(header(response, "Content-Security-Policy"))
                .contains("default-src 'none'", "script-src 'self'", "connect-src 'self'", "frame-ancestors 'none'")
                .doesNotContain("unsafe", "*", "http");
        assertThat(header(response, "Referrer-Policy")).isEqualTo("no-referrer");
    }

    /** Mo trang tinh khong duoc mo theo bat ky API hay file nao khac. */
    @ParameterizedTest
    @ValueSource(strings = {"GET /accounts", "GET /accounts/1", "GET /customers", "GET /staff", "GET /transactions/1",
            "POST /transfers", "POST /", "POST /ui/app.js", "GET /application.yml", "GET /ui%2F..%2Fcustomers",
            "GET /khong-co"})
    void everythingElseStillNeedsLogin(String request) throws Exception {
        String[] parts = request.split(" ");

        assertThat(send(parts[0], parts[1]).statusCode()).isIn(400, 401);
    }

    @Test
    void missingAsset_isNotFound() throws Exception {
        HttpResponse<String> response = send("GET", "/ui/khong-co.js");

        assertThat(response.statusCode()).isEqualTo(404);
        assertThat(response.body()).contains("RESOURCE_NOT_FOUND");
    }

    /** Moi ma o SRS muc 8.4 va trong ErrorCode phai co thong bao tieng Viet. */
    @Test
    void everyErrorCodeHasAMessage() throws IOException {
        String srs = Files.readString(Path.of("docs/srs.md"));
        String table = srs.substring(srs.indexOf("### 8.4"), srs.indexOf("## 9. "));
        TreeSet<String> codes = new TreeSet<>();
        Pattern.compile("(?m)^\\| `([A-Z_]+)` \\|").matcher(table).results().forEach(m -> codes.add(m.group(1)));
        for (ErrorCode code : ErrorCode.values()) {
            codes.add(code.name());
        }
        String messages = Files.readString(STATIC.resolve("ui/messages.js"));

        assertThat(codes).contains("INTERNAL_ERROR", "VALIDATION_ERROR", "INSUFFICIENT_BALANCE");
        assertThat(codes).allSatisfy(code -> assertThat(messages).contains("\n  " + code + ": '"));
    }

    /** Du lieu chi duoc hien bang text node; khong co loi tat nao bien chuoi thanh HTML hay ma. */
    @Test
    void scriptsNeverTurnTextIntoHtml() throws IOException {
        for (String file : new String[] {"app.js", "api.js", "messages.js", "dom.js", "view.js",
                "money-order.js", "history.js", "customer.js", "staff.js", "icons.js", "account-card.js",
                "chart.js", "report.js", "recipients.js"}) {
            assertThat(Files.readString(STATIC.resolve("ui").resolve(file)))
                    .doesNotContain("innerHTML", "outerHTML", "insertAdjacentHTML", "document.write", "eval(");
        }
        assertThat(Files.readString(STATIC.resolve("index.html"))).doesNotContain("style=", "onload=", "http://", "https://");
    }

    private HttpResponse<String> send(String method, String path) throws Exception {
        return client.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .method(method, HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.ofString());
    }

    private static String header(HttpResponse<?> response, String name) {
        return response.headers().firstValue(name).orElse("");
    }
}

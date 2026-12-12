package io.github.selenajiro.europolitik;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Requests every page the way a logged-out browser would and checks that it renders and
 * that the shared stylesheet and scripts it depends on are reachable. Catches security
 * config and template mistakes that the API tests never see.
 */
class PageSmokeTest extends AbstractIntegrationTest {

    private static final MediaType TEXT_CSS = MediaType.parseMediaType("text/css");

    /** Local stylesheet and script references inside a page, for example src="/js/auth.js". */
    private static final Pattern LOCAL_ASSET = Pattern.compile("(?:href|src)=\"(/(?:css|js)/[^\"]+)\"");

    @Autowired
    private TestRestTemplate restTemplate;

    static Stream<String> pages() {
        // The country page renders the same template for any id; its data is loaded by the browser.
        return Stream.of("/map", "/news", "/timeline", "/compare", "/login", "/account", "/countries/1");
    }

    static Stream<String> pagesUsingCommonScript() {
        return Stream.of("/map", "/countries/1", "/compare");
    }

    @ParameterizedTest
    @MethodSource("pages")
    void pageLoadsForLoggedOutVisitor(String page) {
        ResponseEntity<String> response = getPage(page);

        assertThat(response.getStatusCode()).as(page).isEqualTo(HttpStatus.OK);
        assertThat(response.getHeaders().getContentType()).as(page).isNotNull();
        assertThat(response.getHeaders().getContentType().isCompatibleWith(MediaType.TEXT_HTML))
                .as(page).isTrue();
    }

    @ParameterizedTest
    @MethodSource("pages")
    void pageIncludesSharedStylesheetAndAuthScript(String page) {
        String html = getPage(page).getBody();

        assertThat(html).as(page).contains("/css/app.css").contains("/js/auth.js");
    }

    @ParameterizedTest
    @MethodSource("pagesUsingCommonScript")
    void pagesThatUseSharedHelpersIncludeCommonScript(String page) {
        assertThat(getPage(page).getBody()).as(page).contains("/js/common.js");
    }

    @ParameterizedTest
    @MethodSource("pages")
    void everyLocalAssetAPageReferencesIsReachableWithoutLogin(String page) {
        List<String> assets = localAssets(getPage(page).getBody());

        assertThat(assets).as(page + " should reference local css or js").isNotEmpty();
        for (String asset : assets) {
            ResponseEntity<String> response = restTemplate.getForEntity(asset, String.class);
            assertThat(response.getStatusCode()).as(page + " -> " + asset).isEqualTo(HttpStatus.OK);
        }
    }

    @Test
    void stylesheetIsServedAsCssWithTheColorTokens() {
        ResponseEntity<String> response = restTemplate.getForEntity("/css/app.css", String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getHeaders().getContentType()).isNotNull();
        assertThat(response.getHeaders().getContentType().isCompatibleWith(TEXT_CSS)).isTrue();
        assertThat(response.getBody()).contains("--ocean").contains("--land-eu");
    }

    private ResponseEntity<String> getPage(String path) {
        HttpHeaders headers = new HttpHeaders();
        headers.setAccept(List.of(MediaType.TEXT_HTML));
        return restTemplate.exchange(path, HttpMethod.GET, new HttpEntity<>(headers), String.class);
    }

    private static List<String> localAssets(String html) {
        List<String> assets = new ArrayList<>();
        Matcher matcher = LOCAL_ASSET.matcher(html == null ? "" : html);
        while (matcher.find()) {
            assets.add(matcher.group(1));
        }
        return assets;
    }
}

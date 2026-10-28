package cl.goldenoddjobs.bff.config;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class ApiSecretFilterTest {

    private MockHttpServletRequest request(String method, String path, String secret) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        if (secret != null) request.addHeader(ApiSecretFilter.HEADER, secret);
        return request;
    }

    @Test
    void noticeWithoutSecretReturns401() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);
        new ApiSecretFilter("s3cr3t", false).doFilter(request("POST", "/api/notice", null), response, chain);
        assertEquals(401, response.getStatus());
        verifyNoInteractions(chain);
    }

    @Test
    void noticeWithWrongSecretReturns401() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        new ApiSecretFilter("s3cr3t", false).doFilter(request("POST", "/api/notice", "other"), response, mock(FilterChain.class));
        assertEquals(401, response.getStatus());
    }

    @Test
    void noticeWithCorrectSecretPasses() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);
        MockHttpServletRequest request = request("POST", "/api/notice", "s3cr3t");
        new ApiSecretFilter("s3cr3t", false).doFilter(request, response, chain);
        verify(chain).doFilter(request, response);
    }

    @Test
    void otherRoutesOnlyRequireSecretInStrictMode() throws Exception {
        FilterChain chain = mock(FilterChain.class);
        MockHttpServletRequest request = request("GET", "/api/informes", null);
        new ApiSecretFilter("s3cr3t", false).doFilter(request, new MockHttpServletResponse(), chain);
        verify(chain).doFilter(eq(request), any());

        MockHttpServletResponse response = new MockHttpServletResponse();
        new ApiSecretFilter("s3cr3t", true).doFilter(request("GET", "/api/informes", null), response, mock(FilterChain.class));
        assertEquals(401, response.getStatus());
    }

    @Test
    void healthAndPreflightAlwaysPass() throws Exception {
        FilterChain chain = mock(FilterChain.class);
        ApiSecretFilter filter = new ApiSecretFilter("s3cr3t", true);
        filter.doFilter(request("GET", "/api/health", null), new MockHttpServletResponse(), chain);
        filter.doFilter(request("OPTIONS", "/api/notice", null), new MockHttpServletResponse(), chain);
        verify(chain, times(2)).doFilter(any(), any());
    }
}

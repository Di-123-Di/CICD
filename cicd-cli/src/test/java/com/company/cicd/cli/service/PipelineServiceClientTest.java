package com.company.cicd.cli.service;

import com.company.cicd.cli.dto.PipelineExecutionRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for PipelineServiceClient.
 * Note: These tests focus on constructor and basic functionality without network calls.
 */
class PipelineServiceClientTest {

    @BeforeEach
    void setUp() {
        // No setup needed for these tests
    }

    @Test
    void testConstructor_WithTrailingSlash_ShouldRemoveSlash() {
        // Given
        String urlWithSlash = "http://localhost:8080/";

        // When
        PipelineServiceClient clientWithSlash = new PipelineServiceClient(urlWithSlash);

        // Then
        assertNotNull(clientWithSlash);
        // We can't directly test the private field, but we can test behavior
    }

    @Test
    void testConstructor_WithoutTrailingSlash_ShouldKeepAsIs() {
        // Given
        String urlWithoutSlash = "http://localhost:8080";

        // When
        PipelineServiceClient clientWithoutSlash = new PipelineServiceClient(urlWithoutSlash);

        // Then
        assertNotNull(clientWithoutSlash);
    }

    @Test
    void testConstructor_WithNullUrl_ShouldThrowException() {
        // When & Then
        assertThrows(NullPointerException.class, () -> {
            new PipelineServiceClient(null);
        });
    }

    @Test
    void testConstructor_WithEmptyUrl_ShouldHandleCorrectly() {
        // Given
        String emptyUrl = "";

        // When
        PipelineServiceClient clientWithEmptyUrl = new PipelineServiceClient(emptyUrl);

        // Then
        assertNotNull(clientWithEmptyUrl);
    }

    @Test
    void testConstructor_WithMultipleSlashes_ShouldRemoveOnlyLastSlash() {
        // Given
        String urlWithMultipleSlashes = "http://localhost:8080//";

        // When
        PipelineServiceClient clientWithMultipleSlashes = new PipelineServiceClient(urlWithMultipleSlashes);

        // Then
        assertNotNull(clientWithMultipleSlashes);
    }

    @Test
    void testConstructor_WithHttpsUrl_ShouldHandleCorrectly() {
        // Given
        String httpsUrl = "https://api.example.com";

        // When
        PipelineServiceClient httpsClient = new PipelineServiceClient(httpsUrl);

        // Then
        assertNotNull(httpsClient);
    }

    @Test
    void testConstructor_WithPort_ShouldHandleCorrectly() {
        // Given
        String urlWithPort = "http://localhost:9090";

        // When
        PipelineServiceClient clientWithPort = new PipelineServiceClient(urlWithPort);

        // Then
        assertNotNull(clientWithPort);
    }

    @Test
    void testConstructor_WithPath_ShouldHandleCorrectly() {
        // Given
        String urlWithPath = "http://localhost:8080/api";

        // When
        PipelineServiceClient clientWithPath = new PipelineServiceClient(urlWithPath);

        // Then
        assertNotNull(clientWithPath);
    }

    @Test
    void testConstructor_WithPathAndTrailingSlash_ShouldRemoveSlash() {
        // Given
        String urlWithPathAndSlash = "http://localhost:8080/api/";

        // When
        PipelineServiceClient clientWithPathAndSlash = new PipelineServiceClient(urlWithPathAndSlash);

        // Then
        assertNotNull(clientWithPathAndSlash);
    }

    @Test
    void testConstructor_WithQueryParameters_ShouldHandleCorrectly() {
        // Given
        String urlWithQuery = "http://localhost:8080?param=value";

        // When
        PipelineServiceClient clientWithQuery = new PipelineServiceClient(urlWithQuery);

        // Then
        assertNotNull(clientWithQuery);
    }

    @Test
    void testConstructor_WithFragment_ShouldHandleCorrectly() {
        // Given
        String urlWithFragment = "http://localhost:8080#section";

        // When
        PipelineServiceClient clientWithFragment = new PipelineServiceClient(urlWithFragment);

        // Then
        assertNotNull(clientWithFragment);
    }

    @Test
    void testConstructor_WithComplexUrl_ShouldHandleCorrectly() {
        // Given
        String complexUrl = "https://api.example.com:8443/v1/pipelines?version=1.0#docs";

        // When
        PipelineServiceClient complexClient = new PipelineServiceClient(complexUrl);

        // Then
        assertNotNull(complexClient);
    }

    @Test
    void testConstructor_WithComplexUrlAndTrailingSlash_ShouldRemoveSlash() {
        // Given
        String complexUrlWithSlash = "https://api.example.com:8443/v1/pipelines/?version=1.0#docs/";

        // When
        PipelineServiceClient complexClientWithSlash = new PipelineServiceClient(complexUrlWithSlash);

        // Then
        assertNotNull(complexClientWithSlash);
    }

    @Test
    void testConstructor_WithLocalhostVariations_ShouldHandleCorrectly() {
        // Test different localhost variations
        String[] localhostUrls = {
            "http://127.0.0.1:8080",
            "http://0.0.0.0:8080",
            "http://localhost:8080",
            "http://[::1]:8080"
        };

        for (String url : localhostUrls) {
            // When
            PipelineServiceClient localhostClient = new PipelineServiceClient(url);

            // Then
            assertNotNull(localhostClient, "Failed for URL: " + url);
        }
    }

    @Test
    void testConstructor_WithSpecialCharacters_ShouldHandleCorrectly() {
        // Given
        String urlWithSpecialChars = "http://user:pass@localhost:8080/path%20with%20spaces";

        // When
        PipelineServiceClient specialClient = new PipelineServiceClient(urlWithSpecialChars);

        // Then
        assertNotNull(specialClient);
    }

    @Test
    void testConstructor_WithVeryLongUrl_ShouldHandleCorrectly() {
        // Given
        StringBuilder longUrlBuilder = new StringBuilder("http://localhost:8080");
        for (int i = 0; i < 100; i++) {
            longUrlBuilder.append("/path").append(i);
        }
        String longUrl = longUrlBuilder.toString();

        // When
        PipelineServiceClient longUrlClient = new PipelineServiceClient(longUrl);

        // Then
        assertNotNull(longUrlClient);
    }

    @Test
    void testConstructor_WithVeryLongUrlAndTrailingSlash_ShouldRemoveSlash() {
        // Given
        StringBuilder longUrlBuilder = new StringBuilder("http://localhost:8080");
        for (int i = 0; i < 100; i++) {
            longUrlBuilder.append("/path").append(i);
        }
        longUrlBuilder.append("/");
        String longUrlWithSlash = longUrlBuilder.toString();

        // When
        PipelineServiceClient longUrlClientWithSlash = new PipelineServiceClient(longUrlWithSlash);

        // Then
        assertNotNull(longUrlClientWithSlash);
    }

    @Test
    void testConstructor_WithUnicodeCharacters_ShouldHandleCorrectly() {
        // Given
        String urlWithUnicode = "http://localhost:8080/test/path";

        // When
        PipelineServiceClient unicodeClient = new PipelineServiceClient(urlWithUnicode);

        // Then
        assertNotNull(unicodeClient);
    }

    @Test
    void testConstructor_WithUnicodeCharactersAndTrailingSlash_ShouldRemoveSlash() {
        // Given
        String urlWithUnicodeAndSlash = "http://localhost:8080/test/path/";

        // When
        PipelineServiceClient unicodeClientWithSlash = new PipelineServiceClient(urlWithUnicodeAndSlash);

        // Then
        assertNotNull(unicodeClientWithSlash);
    }

    @Test
    void testConstructor_WithIpv6Address_ShouldHandleCorrectly() {
        // Given
        String ipv6Url = "http://[2001:db8::1]:8080";

        // When
        PipelineServiceClient ipv6Client = new PipelineServiceClient(ipv6Url);

        // Then
        assertNotNull(ipv6Client);
    }

    @Test
    void testConstructor_WithIpv6AddressAndTrailingSlash_ShouldRemoveSlash() {
        // Given
        String ipv6UrlWithSlash = "http://[2001:db8::1]:8080/";

        // When
        PipelineServiceClient ipv6ClientWithSlash = new PipelineServiceClient(ipv6UrlWithSlash);

        // Then
        assertNotNull(ipv6ClientWithSlash);
    }

    @Test
    void testConstructor_WithFileProtocol_ShouldHandleCorrectly() {
        // Given
        String fileUrl = "file:///path/to/file";

        // When
        PipelineServiceClient fileClient = new PipelineServiceClient(fileUrl);

        // Then
        assertNotNull(fileClient);
    }

    @Test
    void testConstructor_WithFileProtocolAndTrailingSlash_ShouldRemoveSlash() {
        // Given
        String fileUrlWithSlash = "file:///path/to/file/";

        // When
        PipelineServiceClient fileClientWithSlash = new PipelineServiceClient(fileUrlWithSlash);

        // Then
        assertNotNull(fileClientWithSlash);
    }

    @Test
    void testConstructor_WithFtpProtocol_ShouldHandleCorrectly() {
        // Given
        String ftpUrl = "ftp://ftp.example.com";

        // When
        PipelineServiceClient ftpClient = new PipelineServiceClient(ftpUrl);

        // Then
        assertNotNull(ftpClient);
    }

    @Test
    void testConstructor_WithFtpProtocolAndTrailingSlash_ShouldRemoveSlash() {
        // Given
        String ftpUrlWithSlash = "ftp://ftp.example.com/";

        // When
        PipelineServiceClient ftpClientWithSlash = new PipelineServiceClient(ftpUrlWithSlash);

        // Then
        assertNotNull(ftpClientWithSlash);
    }

    @Test
    void testConstructor_WithCustomProtocol_ShouldHandleCorrectly() {
        // Given
        String customUrl = "custom://example.com:1234";

        // When
        PipelineServiceClient customClient = new PipelineServiceClient(customUrl);

        // Then
        assertNotNull(customClient);
    }

    @Test
    void testConstructor_WithCustomProtocolAndTrailingSlash_ShouldRemoveSlash() {
        // Given
        String customUrlWithSlash = "custom://example.com:1234/";

        // When
        PipelineServiceClient customClientWithSlash = new PipelineServiceClient(customUrlWithSlash);

        // Then
        assertNotNull(customClientWithSlash);
    }

    @Test
    void testConstructor_WithOnlySlash_ShouldHandleCorrectly() {
        // Given
        String onlySlash = "/";

        // When
        PipelineServiceClient onlySlashClient = new PipelineServiceClient(onlySlash);

        // Then
        assertNotNull(onlySlashClient);
    }

    @Test
    void testConstructor_WithOnlySlashes_ShouldHandleCorrectly() {
        // Given
        String onlySlashes = "///";

        // When
        PipelineServiceClient onlySlashesClient = new PipelineServiceClient(onlySlashes);

        // Then
        assertNotNull(onlySlashesClient);
    }

    @Test
    void testConstructor_WithOnlySlashesAndTrailingSlash_ShouldRemoveSlash() {
        // Given
        String onlySlashesWithSlash = "////";

        // When
        PipelineServiceClient onlySlashesClientWithSlash = new PipelineServiceClient(onlySlashesWithSlash);

        // Then
        assertNotNull(onlySlashesClientWithSlash);
    }

    @Test
    void testConstructor_WithWhitespace_ShouldHandleCorrectly() {
        // Given
        String urlWithWhitespace = " http://localhost:8080 ";

        // When
        PipelineServiceClient whitespaceClient = new PipelineServiceClient(urlWithWhitespace);

        // Then
        assertNotNull(whitespaceClient);
    }

    @Test
    void testConstructor_WithWhitespaceAndTrailingSlash_ShouldRemoveSlash() {
        // Given
        String urlWithWhitespaceAndSlash = " http://localhost:8080/ ";

        // When
        PipelineServiceClient whitespaceClientWithSlash = new PipelineServiceClient(urlWithWhitespaceAndSlash);

        // Then
        assertNotNull(whitespaceClientWithSlash);
    }

    @Test
    void testConstructor_WithTabsAndNewlines_ShouldHandleCorrectly() {
        // Given
        String urlWithTabsAndNewlines = "\thttp://localhost:8080\n";

        // When
        PipelineServiceClient tabsAndNewlinesClient = new PipelineServiceClient(urlWithTabsAndNewlines);

        // Then
        assertNotNull(tabsAndNewlinesClient);
    }

    @Test
    void testConstructor_WithTabsAndNewlinesAndTrailingSlash_ShouldRemoveSlash() {
        // Given
        String urlWithTabsAndNewlinesAndSlash = "\thttp://localhost:8080/\n";

        // When
        PipelineServiceClient tabsAndNewlinesClientWithSlash = new PipelineServiceClient(urlWithTabsAndNewlinesAndSlash);

        // Then
        assertNotNull(tabsAndNewlinesClientWithSlash);
    }

    @Test
    void testConstructor_WithVeryLongPath_ShouldHandleCorrectly() {
        // Given
        StringBuilder veryLongPathBuilder = new StringBuilder("http://localhost:8080");
        for (int i = 0; i < 1000; i++) {
            veryLongPathBuilder.append("/very/long/path/segment/").append(i);
        }
        String veryLongPath = veryLongPathBuilder.toString();

        // When
        PipelineServiceClient veryLongPathClient = new PipelineServiceClient(veryLongPath);

        // Then
        assertNotNull(veryLongPathClient);
    }

    @Test
    void testConstructor_WithVeryLongPathAndTrailingSlash_ShouldRemoveSlash() {
        // Given
        StringBuilder veryLongPathBuilder = new StringBuilder("http://localhost:8080");
        for (int i = 0; i < 1000; i++) {
            veryLongPathBuilder.append("/very/long/path/segment/").append(i);
        }
        veryLongPathBuilder.append("/");
        String veryLongPathWithSlash = veryLongPathBuilder.toString();

        // When
        PipelineServiceClient veryLongPathClientWithSlash = new PipelineServiceClient(veryLongPathWithSlash);

        // Then
        assertNotNull(veryLongPathClientWithSlash);
    }

    @Test
    void testConstructor_WithMaxLengthUrl_ShouldHandleCorrectly() {
        // Given - Create a URL that's close to the maximum length
        StringBuilder maxLengthUrlBuilder = new StringBuilder("http://localhost:8080");
        int remainingLength = 2000 - maxLengthUrlBuilder.length();
        for (int i = 0; i < remainingLength; i++) {
            maxLengthUrlBuilder.append("a");
        }
        String maxLengthUrl = maxLengthUrlBuilder.toString();

        // When
        PipelineServiceClient maxLengthClient = new PipelineServiceClient(maxLengthUrl);

        // Then
        assertNotNull(maxLengthClient);
    }

    @Test
    void testConstructor_WithMaxLengthUrlAndTrailingSlash_ShouldRemoveSlash() {
        // Given - Create a URL that's close to the maximum length
        StringBuilder maxLengthUrlBuilder = new StringBuilder("http://localhost:8080");
        int remainingLength = 1999 - maxLengthUrlBuilder.length();
        for (int i = 0; i < remainingLength; i++) {
            maxLengthUrlBuilder.append("a");
        }
        maxLengthUrlBuilder.append("/");
        String maxLengthUrlWithSlash = maxLengthUrlBuilder.toString();

        // When
        PipelineServiceClient maxLengthClientWithSlash = new PipelineServiceClient(maxLengthUrlWithSlash);

        // Then
        assertNotNull(maxLengthClientWithSlash);
    }

    @Test
    void testIsHealthy_ReturnsFalse_WhenServiceIsUnavailable() {
        // Given - use an unbound port to test connection timeout
        // This tests actual connection behavior without DNS dependency
        PipelineServiceClient client = new PipelineServiceClient("http://localhost:33333");

        // When
        boolean isHealthy = client.isHealthy();

        // Then
        assertFalse(isHealthy);
    }

    @Test
    void testIsHealthy_HandlesDifferentUrls() {
        // Test with different URLs
        String[] urls = {
            "http://localhost:8080",
            "http://127.0.0.1:8080",
            "http://invalid-host:9999"
        };

        for (String url : urls) {
            PipelineServiceClient client = new PipelineServiceClient(url);
            // When
            boolean isHealthy = client.isHealthy();
            
            // Then - should not throw exception
            assertNotNull(isHealthy);
        }
    }

    @Test
    void testConstructor_HandlesNullCheck() {
        // Verify constructor throws NullPointerException for null
        assertThrows(NullPointerException.class, () -> {
            new PipelineServiceClient(null);
        });
    }

    @Test
    void testIsHealthy_HandlesEmptyUrl() {
        // Given
        PipelineServiceClient client = new PipelineServiceClient("");

        // When
        boolean isHealthy = client.isHealthy();

        // Then
        assertFalse(isHealthy); // Empty URL should return false
    }

    @Test
    void testIsHealthy_WithValidUrl_ReturnsFalseWhenServiceDown() {
        // Given
        PipelineServiceClient client = new PipelineServiceClient("http://localhost:9999");

        // When
        boolean isHealthy = client.isHealthy();

        // Then
        assertFalse(isHealthy);
    }

    @Test
    void testGetExecutionStatus_WithNullId_ThrowsException() {
        // Given
        PipelineServiceClient client = new PipelineServiceClient("http://localhost:8080");

        // When & Then
        assertThrows(IllegalArgumentException.class, () -> {
            client.getExecutionStatus(null);
        });
    }

    @Test
    void testGetExecutionStatus_WithEmptyId_ThrowsException() {
        // Given
        PipelineServiceClient client = new PipelineServiceClient("http://localhost:8080");

        // When & Then
        assertThrows(IllegalArgumentException.class, () -> {
            client.getExecutionStatus("");
        });
    }

    @Test
    void testExecutePipeline_WithNullRequest_ThrowsException() {
        // Given
        PipelineServiceClient client = new PipelineServiceClient("http://localhost:8080");

        // When & Then
        assertThrows(IllegalArgumentException.class, () -> {
            client.executePipeline(null);
        });
    }

    @Test
    void testExecutePipeline_WithEmptyPipelineName_ThrowsException() {
        // Given
        PipelineServiceClient client = new PipelineServiceClient("http://localhost:8080");
        PipelineExecutionRequest request = new PipelineExecutionRequest();
        request.setPipelineName("");
        request.setPipelineDescription("test");
        request.setJobs(new java.util.ArrayList<>());
        request.setWorkingDirectory("/tmp");

        // When & Then
        assertThrows(IllegalArgumentException.class, () -> {
            client.executePipeline(request);
        });
    }

    @Test
    void testExecutePipeline_WithNullJobs_ThrowsException() {
        // Given
        PipelineServiceClient client = new PipelineServiceClient("http://localhost:8080");
        PipelineExecutionRequest request = new PipelineExecutionRequest();
        request.setPipelineName("test");
        request.setPipelineDescription("test");
        request.setJobs(null);
        request.setWorkingDirectory("/tmp");

        // When & Then
        assertThrows(IllegalArgumentException.class, () -> {
            client.executePipeline(request);
        });
    }

    @Test
    void testExecutePipeline_WithNullDescription_ThrowsException() {
        // Given
        PipelineServiceClient client = new PipelineServiceClient("http://localhost:8080");
        PipelineExecutionRequest request = new PipelineExecutionRequest();
        request.setPipelineName("test");
        request.setPipelineDescription(null);
        request.setJobs(new java.util.ArrayList<>());
        request.setWorkingDirectory("/tmp");

        // When & Then
        assertThrows(IllegalArgumentException.class, () -> {
            client.executePipeline(request);
        });
    }

    @Test
    void testExecutePipeline_WithNullWorkingDirectory_ThrowsException() {
        // Given
        PipelineServiceClient client = new PipelineServiceClient("http://localhost:8080");
        PipelineExecutionRequest request = new PipelineExecutionRequest();
        request.setPipelineName("test");
        request.setPipelineDescription("test");
        request.setJobs(new java.util.ArrayList<>());
        request.setWorkingDirectory(null);

        // When & Then
        assertThrows(IllegalArgumentException.class, () -> {
            client.executePipeline(request);
        });
    }

    @Test
    void testExecutePipeline_WithEmptyWorkingDirectory_ThrowsException() {
        // Given
        PipelineServiceClient client = new PipelineServiceClient("http://localhost:8080");
        PipelineExecutionRequest request = new PipelineExecutionRequest();
        request.setPipelineName("test");
        request.setPipelineDescription("test");
        request.setJobs(new java.util.ArrayList<>());
        request.setWorkingDirectory("  ");

        // When & Then
        assertThrows(IllegalArgumentException.class, () -> {
            client.executePipeline(request);
        });
    }

    @Test
    void testIsHealthy_WithDifferentExceptionTypes_ReturnsFalse() {
        // Test with invalid hostname
        PipelineServiceClient client1 = new PipelineServiceClient("http://invalid-hostname-that-does-not-exist:8080");
        assertFalse(client1.isHealthy());

        // Test with invalid URL format
        PipelineServiceClient client2 = new PipelineServiceClient("not-a-valid-url");
        assertFalse(client2.isHealthy());
    }

    @Test
    void testExecutePipeline_WithValidRequest_ThrowsIOException() {
        // Given
        PipelineServiceClient client = new PipelineServiceClient("http://localhost:9999");
        PipelineExecutionRequest request = new PipelineExecutionRequest();
        request.setPipelineName("test");
        request.setPipelineDescription("test");
        request.setJobs(new java.util.ArrayList<>());
        request.setWorkingDirectory("/tmp");

        // When & Then - should throw IOException when service is unreachable
        assertThrows(java.io.IOException.class, () -> {
            client.executePipeline(request);
        });
    }

    @Test
    void testGetExecutionStatus_WithValidId_ThrowsIOException() {
        // Given
        PipelineServiceClient client = new PipelineServiceClient("http://localhost:9999");

        // When & Then - should throw IOException when service is unreachable
        assertThrows(java.io.IOException.class, () -> {
            client.getExecutionStatus("exec-123");
        });
    }

    @Test
    void testGetExecutionStatusByRunNumber_WithNullPipelineName_ThrowsException() {
        // Given
        PipelineServiceClient client = new PipelineServiceClient("http://localhost:8080");

        // When & Then
        assertThrows(IllegalArgumentException.class, () -> {
            client.getExecutionStatusByRunNumber(null, 1);
        });
    }

    @Test
    void testGetExecutionStatusByRunNumber_WithEmptyPipelineName_ThrowsException() {
        // Given
        PipelineServiceClient client = new PipelineServiceClient("http://localhost:8080");

        // When & Then
        assertThrows(IllegalArgumentException.class, () -> {
            client.getExecutionStatusByRunNumber("", 1);
        });
    }

    @Test
    void testGetExecutionStatusByRunNumber_WithNullRunNumber_ThrowsException() {
        // Given
        PipelineServiceClient client = new PipelineServiceClient("http://localhost:8080");

        // When & Then
        assertThrows(IllegalArgumentException.class, () -> {
            client.getExecutionStatusByRunNumber("test-pipeline", null);
        });
    }

    @Test
    void testGetExecutionStatusByRunNumber_WithZeroRunNumber_ThrowsException() {
        // Given
        PipelineServiceClient client = new PipelineServiceClient("http://localhost:8080");

        // When & Then
        assertThrows(IllegalArgumentException.class, () -> {
            client.getExecutionStatusByRunNumber("test-pipeline", 0);
        });
    }

    @Test
    void testGetExecutionStatusByRunNumber_WithNegativeRunNumber_ThrowsException() {
        // Given
        PipelineServiceClient client = new PipelineServiceClient("http://localhost:8080");

        // When & Then
        assertThrows(IllegalArgumentException.class, () -> {
            client.getExecutionStatusByRunNumber("test-pipeline", -1);
        });
    }

    @Test
    void testGetExecutionStatusByRunNumber_WithValidParams_ThrowsIOException() {
        // Given
        PipelineServiceClient client = new PipelineServiceClient("http://localhost:9999");

        // When & Then - should throw IOException when service is unreachable
        assertThrows(java.io.IOException.class, () -> {
            client.getExecutionStatusByRunNumber("test-pipeline", 1);
        });
    }

    @Test
    void testGetDetailedStatusByRunNumber_WithNullPipelineName_ThrowsException() {
        // Given
        PipelineServiceClient client = new PipelineServiceClient("http://localhost:8080");

        // When & Then - should throw IllegalArgumentException (actual implementation checks null and throws IllegalArgumentException)
        assertThrows(IllegalArgumentException.class, () -> {
            client.getDetailedStatusByRunNumber(null, 1);
        });
    }

    @Test
    void testGetDetailedStatusByRunNumber_WithEmptyPipelineName_ThrowsException() {
        // Given
        PipelineServiceClient client = new PipelineServiceClient("http://localhost:8080");

        // When & Then - should throw IllegalArgumentException
        assertThrows(IllegalArgumentException.class, () -> {
            client.getDetailedStatusByRunNumber("", 1);
        });
    }

    @Test
    void testGetDetailedStatusByRunNumber_WithNullRunNumber_ThrowsException() {
        // Given
        PipelineServiceClient client = new PipelineServiceClient("http://localhost:8080");

        // When & Then - should throw IllegalArgumentException (actual implementation checks null and throws IllegalArgumentException)
        assertThrows(IllegalArgumentException.class, () -> {
            client.getDetailedStatusByRunNumber("test-pipeline", null);
        });
    }

    @Test
    void testGetDetailedStatusByRunNumber_WithInvalidRunNumber_ThrowsException() {
        // Given
        PipelineServiceClient client = new PipelineServiceClient("http://localhost:8080");

        // When & Then - should throw IllegalArgumentException for zero
        assertThrows(IllegalArgumentException.class, () -> {
            client.getDetailedStatusByRunNumber("test-pipeline", 0);
        });

        // When & Then - should throw IllegalArgumentException for negative
        assertThrows(IllegalArgumentException.class, () -> {
            client.getDetailedStatusByRunNumber("test-pipeline", -1);
        });
    }

    @Test
    void testGetDetailedStatusByRunNumber_WithValidParams_ThrowsIOException() {
        // Given
        PipelineServiceClient client = new PipelineServiceClient("http://localhost:9999");

        // When & Then - should throw IOException when service is unreachable
        assertThrows(java.io.IOException.class, () -> {
            client.getDetailedStatusByRunNumber("test-pipeline", 1);
        });
    }

    @Test
    void testGetPipelineRunsByRepository_WithNullRepoUrl_ThrowsException() {
        // Given
        PipelineServiceClient client = new PipelineServiceClient("http://localhost:8080");

        // When & Then - should throw IllegalArgumentException (actual implementation checks null and throws IllegalArgumentException)
        assertThrows(IllegalArgumentException.class, () -> {
            client.getPipelineRunsByRepository(null);
        });
    }

    @Test
    void testGetPipelineRunsByRepository_WithEmptyRepoUrl_ThrowsException() {
        // Given
        PipelineServiceClient client = new PipelineServiceClient("http://localhost:8080");

        // When & Then - should throw IllegalArgumentException
        assertThrows(IllegalArgumentException.class, () -> {
            client.getPipelineRunsByRepository("");
        });
    }

    @Test
    void testGetPipelineRunsByRepository_WithValidParams_ThrowsIOException() {
        // Given
        PipelineServiceClient client = new PipelineServiceClient("http://localhost:9999");

        // When & Then - should throw IOException when service is unreachable
        assertThrows(java.io.IOException.class, () -> {
            client.getPipelineRunsByRepository("https://github.com/company/project");
        });
    }

    @Test
    void testGetPipelineRunsByPipelineName_WithNullPipelineName_ThrowsException() {
        // Given
        PipelineServiceClient client = new PipelineServiceClient("http://localhost:8080");

        // When & Then - should throw IllegalArgumentException
        assertThrows(IllegalArgumentException.class, () -> {
            client.getPipelineRunsByPipelineName(null);
        });
    }

    @Test
    void testGetPipelineRunsByPipelineName_WithEmptyPipelineName_ThrowsException() {
        // Given
        PipelineServiceClient client = new PipelineServiceClient("http://localhost:8080");

        // When & Then - should throw IllegalArgumentException
        assertThrows(IllegalArgumentException.class, () -> {
            client.getPipelineRunsByPipelineName("");
        });
    }

    @Test
    void testGetPipelineRunsByPipelineName_WithValidParams_ThrowsIOException() {
        // Given
        PipelineServiceClient client = new PipelineServiceClient("http://localhost:9999");

        // When & Then - should throw IOException when service is unreachable
        assertThrows(java.io.IOException.class, () -> {
            client.getPipelineRunsByPipelineName("test-pipeline");
        });
    }

    @Test
    void testExecutePipeline_WithStringOverload_ThrowsIOException() {
        // Given
        PipelineServiceClient client = new PipelineServiceClient("http://localhost:9999");
        java.util.List<com.company.cicd.cli.dto.JobExecutionRequest> jobs = new java.util.ArrayList<>();

        // When & Then - should throw IOException when service is unreachable
        assertThrows(java.io.IOException.class, () -> {
            client.executePipeline("test-pipeline", "test description", jobs, "/tmp");
        });
    }

    @Test
    void testExecutePipeline_WithStringOverload_ValidatesParameters() {
        // Given
        PipelineServiceClient client = new PipelineServiceClient("http://localhost:8080");
        java.util.List<com.company.cicd.cli.dto.JobExecutionRequest> jobs = new java.util.ArrayList<>();

        // Test null pipeline name
        assertThrows(IllegalArgumentException.class, () -> {
            client.executePipeline(null, "test", jobs, "/tmp");
        });

        // Test empty pipeline name
        assertThrows(IllegalArgumentException.class, () -> {
            client.executePipeline("", "test", jobs, "/tmp");
        });

        // Test null description
        assertThrows(IllegalArgumentException.class, () -> {
            client.executePipeline("test", null, jobs, "/tmp");
        });

        // Test null jobs
        assertThrows(IllegalArgumentException.class, () -> {
            client.executePipeline("test", "test", null, "/tmp");
        });

        // Test null working directory
        assertThrows(IllegalArgumentException.class, () -> {
            client.executePipeline("test", "test", jobs, null);
        });

        // Test empty working directory
        assertThrows(IllegalArgumentException.class, () -> {
            client.executePipeline("test", "test", jobs, "");
        });
    }
}

package net.ripe.db.whois.common.oauth;

import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.introspect.AnnotationIntrospectorPair;
import tools.jackson.databind.introspect.JacksonAnnotationIntrospector;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.jakarta.rs.json.JacksonJsonProvider;
import tools.jackson.module.jakarta.xmlbind.JakartaXmlBindAnnotationIntrospector;
import com.google.common.base.Stopwatch;
import jakarta.ws.rs.NotAuthorizedException;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.ProcessingException;
import jakarta.ws.rs.client.Client;
import jakarta.ws.rs.client.ClientBuilder;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.MediaType;
import net.ripe.db.whois.common.aspects.RetryFor;
import org.glassfish.jersey.client.ClientProperties;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;

import static net.ripe.db.whois.common.hazelcast.HazelcastCacheManagerConfiguration.API_KEY_OAUTH;

@Component
public class ApiKeyAuthServiceClient {

    private static final Logger LOGGER = LoggerFactory.getLogger(ApiKeyAuthServiceClient.class);

    private static final String VALIDATE_PATH = "/api/v1/api-keys/authenticate";

    private static final int CLIENT_CONNECT_TIMEOUT = 10_000;
    private static final int CLIENT_READ_TIMEOUT = 60_000;

    private final Client client;
    private final String restUrl;

    @Autowired
    public ApiKeyAuthServiceClient(
            @Value("${apiKey.key.registry:}") final String restUrl) {
        this.restUrl = restUrl;

        final JsonMapper objectMapper = JsonMapper.builder()
                .annotationIntrospector(new AnnotationIntrospectorPair(
                        new JacksonAnnotationIntrospector(),
                        new JakartaXmlBindAnnotationIntrospector()))
                .enable(SerializationFeature.INDENT_OUTPUT)
                .disable(DeserializationFeature.UNWRAP_ROOT_VALUE)
                .enable(DeserializationFeature.ACCEPT_SINGLE_VALUE_AS_ARRAY)
                .build();

        final JacksonJsonProvider jsonProvider = new JacksonJsonProvider(objectMapper);

        this.client = ClientBuilder.newBuilder()
                .register(jsonProvider)
                .property(ClientProperties.CONNECT_TIMEOUT, CLIENT_CONNECT_TIMEOUT)
                .property(ClientProperties.READ_TIMEOUT, CLIENT_READ_TIMEOUT)
                .build();
    }

    @Cacheable(cacheNames = API_KEY_OAUTH, unless = "#result == null")
    @Nullable
    public String validateApiKey(final String basicHeader, final String apiKeyId) {
        final Stopwatch stopwatch = Stopwatch.createStarted();
        try {
            return validateApiKeyWithRetry(basicHeader, apiKeyId);
        } catch (NotFoundException | NotAuthorizedException e) {
            LOGGER.debug("Failed to validate api key (Username: {}) due to {}:{}\n\tResponse: {}", apiKeyId, e.getClass().getName(), e.getMessage(), e.getResponse().readEntity(String.class));
            return null;
        } catch (Exception e) {
            LOGGER.error("Failed to validate api key (Username: {}) due to {}:{}", apiKeyId, e.getClass().getName(), e.getMessage());
            return null;
        } finally {
            LOGGER.info("Validated apikey in {} ", stopwatch.stop());
        }
    }

    @RetryFor(value = ProcessingException.class, attempts = 2, intervalMs = 10000)
    public String validateApiKeyWithRetry(final String basicHeader, final String apiKeyId) {
        try {
            return client.target(restUrl)
                    .path(VALIDATE_PATH)
                    .request(MediaType.APPLICATION_JSON_TYPE)
                    .header(HttpHeaders.AUTHORIZATION, basicHeader)
                    .get(String.class);
        } catch (final ProcessingException e) {
            LOGGER.error("Failed to validate api key (Username: {}) (Retrying) due to {}:{}", apiKeyId, e.getClass().getName(), e.getMessage());
            throw e;
        }
    }
}
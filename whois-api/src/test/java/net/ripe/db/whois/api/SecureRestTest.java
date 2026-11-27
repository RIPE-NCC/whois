package net.ripe.db.whois.api;

import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.introspect.AnnotationIntrospectorPair;
import tools.jackson.databind.introspect.JacksonAnnotationIntrospector;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.type.TypeFactory;
import tools.jackson.jakarta.rs.json.JacksonJsonProvider;
import tools.jackson.module.jakarta.xmlbind.JakartaXmlBindAnnotationIntrospector;
import jakarta.ws.rs.client.Client;
import jakarta.ws.rs.client.ClientBuilder;
import jakarta.ws.rs.client.WebTarget;
import net.ripe.db.whois.api.rest.client.RestClientUtils;
import org.glassfish.jersey.media.multipart.MultiPartFeature;

import javax.net.ssl.SSLContext;

/**
 * REST client that uses HTTPS.
 *
 * Only used for testing because we need to connect to "localhost", so
 * hostname verification (SNI) is turned off and self-signed certificates are trusted.
 *
 */
public class SecureRestTest extends RestTest {

    private static final JsonMapper OBJECT_MAPPER = JsonMapper.builder()
            .annotationIntrospector(new AnnotationIntrospectorPair(
                    new JacksonAnnotationIntrospector(),
                    new JakartaXmlBindAnnotationIntrospector()))
            .disable(DeserializationFeature.UNWRAP_ROOT_VALUE)
            .enable(DeserializationFeature.ACCEPT_SINGLE_VALUE_AS_ARRAY)
            .build();

    private static final JacksonJsonProvider JSON_PROVIDER = new JacksonJsonProvider(OBJECT_MAPPER);

    public static WebTarget target(final int port, final String path) {
        return client().target(String.format("https://localhost:%d/%s", port, path));
    }

    public static WebTarget target(final SSLContext sslContext, final int port, final String path) {
        return client(sslContext).target(String.format("https://localhost:%d/%s", port, path));
    }

    private static Client client() {
        return client(RestClientUtils.trustAllSSLContext());
    }

    private static Client client(final SSLContext sslContext) {
        return ClientBuilder.newBuilder()
                .sslContext(sslContext)
                .hostnameVerifier((hostname, session) -> true)
                .register(MultiPartFeature.class)
                .register(JSON_PROVIDER)
                .build();
    }
}

package net.ripe.db.nrtm4.client.client;

import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.introspect.AnnotationIntrospectorPair;
import tools.jackson.databind.introspect.JacksonAnnotationIntrospector;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.type.TypeFactory;
import tools.jackson.jakarta.rs.json.JacksonJsonProvider;
import tools.jackson.module.jakarta.xmlbind.JakartaXmlBindAnnotationIntrospector;
import com.google.common.net.HttpHeaders;
import jakarta.ws.rs.client.Client;
import jakarta.ws.rs.client.ClientBuilder;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import net.ripe.db.nrtm4.client.condition.Nrtm4ClientCondition;
import org.apache.commons.compress.utils.Lists;
import org.eclipse.jetty.http.HttpHeader;
import org.eclipse.jetty.http.HttpScheme;
import org.glassfish.jersey.client.ClientProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Conditional;
import org.springframework.stereotype.Component;

import javax.annotation.Nullable;
import java.net.URI;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
@Conditional(Nrtm4ClientCondition.class)
public class NrtmRestClient {

    private static final Logger LOGGER = LoggerFactory.getLogger(NrtmRestClient.class);

    private final String baseUrl;

    private static final int CLIENT_CONNECT_TIMEOUT = 10_000;

    private static final int CLIENT_READ_TIMEOUT = 60_000;

    private final Client client;

    public NrtmRestClient(@Value("${nrtm.baseUrl}") final String baseUrl) {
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
        this.baseUrl = baseUrl;
    }

    public List<String> getNrtmAvailableSources(){
        try {
            final String response = client.target(baseUrl)
                    .request(MediaType.TEXT_HTML_TYPE)
                    .get(String.class);

            return extractSources(response);
        } catch (final Exception e) {
            LOGGER.error("Unable to get the available sources", e);
            return Lists.newArrayList();
        }
    }

    public String getNotificationFile(final String source){
        return client.target(getUNFPath(source))
                .request()
                .header(HttpHeaders.CONTENT_TYPE, "application/jose+json")
                .get(String.class);
    }

    @Nullable
    public byte[] getSnapshotFile(final String source, final String fileName){
        try {
            final Response response = client.target(calculateFilePath(source, fileName))
                    .request(MediaType.APPLICATION_OCTET_STREAM)
                    .header(HttpHeader.X_FORWARDED_PROTO.asString(), HttpScheme.HTTPS.asString())
                    .get(Response.class);

            return response.readEntity(byte[].class);
        } catch (Exception ex){
            LOGGER.error("Unable to get the records from the snapshot", ex);
            return null;
        }
    }

    @Nullable
    public byte[] getDeltaFile(final String source, final String fileName){
        try {
            final Response response = client.target(calculateFilePath(source, fileName))
                    .request(MediaType.APPLICATION_JSON_TYPE)
                    .get(Response.class);

            return response.readEntity(byte[].class);
        } catch (Exception ex){
            LOGGER.error("Unable to get the records from the snapshot", ex);
            return null;
        }
    }

    private URI calculateFilePath(final String source, final String fileName){
        final String unfPath = getUNFPath(source);
        return URI.create(unfPath).resolve(fileName);
    }

    private String getUNFPath(final String source){
        return String.format("%s/%s/update-notification-file.jose", baseUrl, source);
    }

    private static List<String> extractSources(final String html) {
        final List<String> sources = com.google.common.collect.Lists.newArrayList();

        final String regex = "<a[^>]*>(.*?)</a>";
        final Pattern pattern = Pattern.compile(regex);
        final Matcher matcher = pattern.matcher(html);

        while (matcher.find()) {
            final String source = matcher.group(1).trim();
            sources.add(source);
        }

        return sources;
    }
}

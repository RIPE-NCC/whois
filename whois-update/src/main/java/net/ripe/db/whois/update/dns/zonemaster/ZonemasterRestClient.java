package net.ripe.db.whois.update.dns.zonemaster;

import com.fasterxml.jackson.annotation.JsonInclude;
import org.glassfish.jersey.logging.LoggingFeature;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.jakarta.rs.json.JacksonJsonProvider;
import jakarta.ws.rs.client.Client;
import jakarta.ws.rs.client.ClientBuilder;
import jakarta.ws.rs.client.Entity;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import net.ripe.db.whois.update.dns.zonemaster.domain.ZonemasterRequest;
import org.glassfish.jersey.client.ClientProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class ZonemasterRestClient {

    private Client client;
    private String baseUrl;

    @Autowired
    public ZonemasterRestClient(@Value("${whois.zonemaster.baseUrl:}") final String baseUrl) {
        this.baseUrl = baseUrl;
        this.client = createClient();
    }

    public Response sendRequest(final ZonemasterRequest request) {
        return client
            .target(baseUrl)
            .request(MediaType.APPLICATION_JSON_TYPE)
            .post(Entity.entity(request, MediaType.APPLICATION_JSON));
    }

    private static Client createClient() {
        final JsonMapper objectMapper = JsonMapper.builder()
                .disable(DeserializationFeature.UNWRAP_ROOT_VALUE)
                .enable(DeserializationFeature.ACCEPT_SINGLE_VALUE_AS_ARRAY)
                .enable(SerializationFeature.INDENT_OUTPUT)
                .changeDefaultPropertyInclusion(incl -> incl
                        .withValueInclusion(JsonInclude.Include.NON_NULL)
                        .withContentInclusion(JsonInclude.Include.NON_NULL))
                .build();

        return ClientBuilder.newBuilder()
                .register(new JacksonJsonProvider(objectMapper))
              /*  .register(new LoggingFeature(
                        java.util.logging.Logger.getLogger(ZonemasterRestClient.class.getName()),
                        java.util.logging.Level.,
                        LoggingFeature.Verbosity.PAYLOAD_ANY,
                        8192))*/
                .property(ClientProperties.CONNECT_TIMEOUT, 10 * 1_000)
                .property(ClientProperties.READ_TIMEOUT, 10 * 1_000)
                .build();
    }
}

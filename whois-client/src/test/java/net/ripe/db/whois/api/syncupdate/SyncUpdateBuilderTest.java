package net.ripe.db.whois.api.syncupdate;

import jakarta.ws.rs.core.MultivaluedMap;
import org.junit.jupiter.api.Test;

import javax.net.ssl.HostnameVerifier;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLSocketFactory;
import java.net.URI;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.sameInstance;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class SyncUpdateBuilderTest {

    @Test
    public void defaultClientDoesNotOverrideHttpsVerification() throws Exception {
        final SyncUpdateBuilder.Client client = new SyncUpdateBuilder()
                .setProtocol("https")
                .setHost("localhost")
                .setPort(8443)
                .setSource("TEST")
                .setData("test")
                .build();

        final HttpsURLConnection connection = (HttpsURLConnection) URI
                .create("https://localhost:8443/whois/syncupdates/TEST")
                .toURL()
                .openConnection();
        final HostnameVerifier originalVerifier = connection.getHostnameVerifier();
        final SSLSocketFactory originalFactory = connection.getSSLSocketFactory();

        client.configureHttpsConnection(connection);

        assertThat(connection.getHostnameVerifier(), is(sameInstance(originalVerifier)));
        assertThat(connection.getSSLSocketFactory(), is(sameInstance(originalFactory)));
    }

    @Test
    public void subclassCanOverrideHttpsConfigurationHook() throws Exception {
        final HostnameVerifier customVerifier = (hostname, session) -> "localhost".equals(hostname);
        final SyncUpdateBuilder.Client client = new SyncUpdateBuilder() {
            @Override
            protected Client createClient(
                    final String url,
                    final String protocol,
                    final String host,
                    final Integer port,
                    final String source,
                    final MultivaluedMap<String, String> headers,
                    final String data,
                    final boolean isHelp,
                    final boolean isDiff,
                    final boolean isNew,
                    final boolean isRedirect,
                    final String charset) {
                return new Client(url, protocol, host, port, source, headers, data, isHelp, isDiff, isNew, isRedirect, charset) {
                    @Override
                    protected void configureHttpsConnection(final HttpsURLConnection httpsConnection) {
                        httpsConnection.setHostnameVerifier(customVerifier);
                    }
                };
            }
        }
                .setProtocol("https")
                .setHost("localhost")
                .setPort(8443)
                .setSource("TEST")
                .build();

        final HttpsURLConnection connection = (HttpsURLConnection) URI
                .create("https://localhost:8443/whois/syncupdates/TEST")
                .toURL()
                .openConnection();

        client.configureHttpsConnection(connection);

        assertThat(connection.getHostnameVerifier(), is(sameInstance(customVerifier)));
    }

    @Test
    public void buildWithoutUrlOrHostPortSourceThrowsIllegalStateException() {
        assertThrows(IllegalStateException.class, () -> new SyncUpdateBuilder().build());
    }

    @Test
    public void buildWithUnsupportedCharsetThrowsIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class, () -> new SyncUpdateBuilder()
                .setUrl("https://localhost:8443/whois/syncupdates/TEST")
                .setCharset("INVALID-CHARSET-NAME")
                .build());
    }
}

package net.ripe.db.whois;

import net.ripe.db.whois.api.syncupdate.SyncUpdateBuilder;
import org.junit.jupiter.api.Test;

import javax.net.ssl.HostnameVerifier;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLSocketFactory;
import java.net.URI;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.instanceOf;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.sameInstance;

public class InsecureSyncUpdateBuilderTest {

    @Test
    public void insecureClientOverridesHttpsVerificationForLocalTests() throws Exception {
        final SyncUpdateBuilder.Client client = new InsecureSyncUpdateBuilder()
                .setProtocol("https")
                .setHost("localhost")
                .setPort(8443)
                .setSource("TEST")
                .setData("test")
                .build();

        assertThat(client, is(instanceOf(InsecureSyncUpdateBuilder.InsecureClient.class)));

        final HttpsURLConnection connection = (HttpsURLConnection) URI
                .create("https://localhost:8443/whois/syncupdates/TEST")
                .toURL()
                .openConnection();
        final HostnameVerifier originalVerifier = connection.getHostnameVerifier();
        final SSLSocketFactory originalFactory = connection.getSSLSocketFactory();

        ((InsecureSyncUpdateBuilder.InsecureClient) client).configureHttpsConnection(connection);

        assertThat(connection.getHostnameVerifier(), is(not(sameInstance(originalVerifier))));
        assertThat(connection.getHostnameVerifier().verify("localhost", null), is(true));
        assertThat(connection.getSSLSocketFactory(), is(not(sameInstance(originalFactory))));
    }
}

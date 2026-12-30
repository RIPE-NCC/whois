package net.ripe.db.whois;

import jakarta.ws.rs.core.MultivaluedMap;
import net.ripe.db.whois.api.rest.client.RestClientUtils;
import net.ripe.db.whois.api.syncupdate.SyncUpdateBuilder;

import javax.net.ssl.HttpsURLConnection;

/**
 * Test-only {@link SyncUpdateBuilder} that trusts self-signed certificates used by local end-to-end Jetty fixtures.
 */
public class InsecureSyncUpdateBuilder extends SyncUpdateBuilder {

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
        return new InsecureClient(url, protocol, host, port, source, headers, data, isHelp, isDiff, isNew, isRedirect, charset);
    }

    static class InsecureClient extends Client {

        InsecureClient(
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
            super(url, protocol, host, port, source, headers, data, isHelp, isDiff, isNew, isRedirect, charset);
        }

        @Override
        protected void configureHttpsConnection(final HttpsURLConnection httpsConnection) {
            httpsConnection.setHostnameVerifier((hostname, session) -> true);
            httpsConnection.setSSLSocketFactory(RestClientUtils.trustAllSSLContext().getSocketFactory());
        }
    }
}

package net.ripe.db.whois.api.rest;

import jakarta.ws.rs.NotAuthorizedException;
import jakarta.ws.rs.client.Entity;
import jakarta.ws.rs.client.Invocation;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.MediaType;
import net.ripe.db.whois.api.RestTest;
import net.ripe.db.whois.api.SecureRestTest;
import net.ripe.db.whois.api.rest.domain.Attribute;
import net.ripe.db.whois.api.rest.domain.WhoisObject;
import net.ripe.db.whois.api.rest.domain.WhoisResources;
import net.ripe.db.whois.common.rpsl.AttributeType;
import net.ripe.db.whois.common.rpsl.ObjectType;
import net.ripe.db.whois.common.rpsl.RpslAttribute;
import net.ripe.db.whois.common.rpsl.RpslObject;
import net.ripe.db.whois.common.rpsl.RpslObjectBuilder;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.dao.EmptyResultDataAccessException;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.fail;

@Tag("IntegrationTest")
public class OverrideWithNonTrustedIpOidcTestIntegration extends OverrideWithNonTrustedIpTestIntegration {

    @BeforeAll
    public static void setupApiProperties() {
        System.setProperty("ipranges.trusted", "");
        System.setProperty("oidc.auth.enable","true");
    }

    @AfterAll
    public static void restApiProperties() {
        System.setProperty("ipranges.trusted", "");
        System.clearProperty("oidc.auth.enable");
    }

    @Override
    Invocation.Builder getWebTarget(final String path,
                                    final String mediaType) {

        return SecureRestTest.target(getSecurePort(), path)
                .request(mediaType)
                .header(HttpHeaders.AUTHORIZATION, getBearerTokenForOidc("db_e2e_1"));
    }

    @Test
    public void create_person_with_override_with_sso_succeeds() {
        try {
            getWebTarget("whois/test/person?override=" + encode("db_e2e_1,zoh," +
                    "reason {notify=false}"), "")
                    .post(Entity.entity(map(PAULETH_PALTHEN), MediaType.APPLICATION_XML), WhoisResources.class);

            fail();
        } catch (NotAuthorizedException ex) {
            final WhoisResources whoisResources = ex.getResponse().readEntity(WhoisResources.class);
            RestTest.assertErrorCount(whoisResources, 1);
            RestTest.assertErrorMessage(whoisResources, 0, "Error", "Override only allowed by database administrators");
            assertThat(whoisResources.getTermsAndConditions().getHref(), is(WhoisResources.TERMS_AND_CONDITIONS));
        }
    }

    @Test
    public void update_succeeds() {
        final RpslObject updatedObject = new RpslObjectBuilder(TEST_PERSON).append(new RpslAttribute(AttributeType.REMARKS, "updated")).sort().get();

        try {
            getWebTarget("whois/test/person/TP1-TEST?override=" + encode("db_e2e_1,zoh,reason {notify=false}"), MediaType.APPLICATION_XML)
                .put(Entity.entity(map(updatedObject), MediaType.APPLICATION_XML), WhoisResources.class);

            fail();
        } catch (NotAuthorizedException ex) {
            final WhoisResources whoisResources = ex.getResponse().readEntity(WhoisResources.class);
            RestTest.assertErrorCount(whoisResources, 1);
            RestTest.assertErrorMessage(whoisResources, 0, "Error", "Override only allowed by database administrators");
            assertThat(whoisResources.getTermsAndConditions().getHref(), is(WhoisResources.TERMS_AND_CONDITIONS));
        }
    }

    @Test
    public void delete_person_with_override_with_sso_succeeds() {
        databaseHelper.addObject(RpslObject.parse("" +
                "person:    Test Person2\n" +
                "address:   Singel 258\n" +
                "phone:     +31 6 12345678\n" +
                "nic-hdl:   TP2-TEST\n" +
                "mnt-by:    OWNER-MNT\n" +
                "source:    TEST\n"));

        try {
              getWebTarget("whois/test/person/TP2-TEST?override=" + encode("db_e2e_1," +
                "zoh,reason {notify=false}"), "")
                .delete(WhoisResources.class);

            fail();
        } catch (NotAuthorizedException ex) {
            final WhoisResources whoisResources = ex.getResponse().readEntity(WhoisResources.class);
            RestTest.assertErrorCount(whoisResources, 1);
            RestTest.assertErrorMessage(whoisResources, 0, "Error", "Override only allowed by database administrators");
            assertThat(whoisResources.getTermsAndConditions().getHref(), is(WhoisResources.TERMS_AND_CONDITIONS));
        }
    }

}

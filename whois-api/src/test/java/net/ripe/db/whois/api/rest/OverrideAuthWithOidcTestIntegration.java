package net.ripe.db.whois.api.rest;

import jakarta.ws.rs.client.Entity;
import jakarta.ws.rs.client.Invocation;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import net.ripe.db.whois.api.RestTest;
import net.ripe.db.whois.api.SecureRestTest;
import net.ripe.db.whois.api.httpserver.AbstractHttpsIntegrationTest;
import net.ripe.db.whois.api.rest.domain.WhoisResources;
import net.ripe.db.whois.api.rest.mapper.FormattedClientAttributeMapper;
import net.ripe.db.whois.api.rest.mapper.WhoisObjectMapper;
import net.ripe.db.whois.api.syncupdate.SyncUpdateUtils;
import net.ripe.db.whois.common.domain.User;
import net.ripe.db.whois.common.rpsl.AttributeType;
import net.ripe.db.whois.common.rpsl.ObjectType;
import net.ripe.db.whois.common.rpsl.RpslAttribute;
import net.ripe.db.whois.common.rpsl.RpslObject;
import net.ripe.db.whois.common.rpsl.RpslObjectBuilder;
import net.ripe.db.whois.update.mail.MailSenderStub;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.EmptyResultDataAccessException;

import java.time.LocalDateTime;

import static net.ripe.db.whois.api.rest.OverrideWithNonTrustedIpTestIntegration.PAULETH_PALTHEN;
import static net.ripe.db.whois.api.rest.OverrideWithNonTrustedIpTestIntegration.TEST_PERSON;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * A trusted IP is allowed to use override, but must still authenticate using either the password or OIDC.
 */
@Tag("IntegrationTest")
public class OverrideAuthWithOidcTestIntegration extends AbstractHttpsIntegrationTest {

    private static final RpslObject OWNER_MNT = RpslObject.parse("" +
            "mntner:      OWNER-MNT\n" +
            "descr:       Owner Maintainer\n" +
            "admin-c:     TP1-TEST\n" +
            "upd-to:      noreply@ripe.net\n" +
            "auth:        MD5-PW $1$d9fKeTr2$Si7YudNf4rUGmR71n/cqk/ #test\n" +
            "auth:        SSO person@net.net\n" +
            "mnt-by:      OWNER-MNT\n" +
            "source:      TEST");

    private static final RpslObject PAULETH_PALTHEN_WITH_NOTIFY = new RpslObjectBuilder(PAULETH_PALTHEN)
            .addAttributeSorted(new RpslAttribute(AttributeType.NOTIFY, "notify_test@ripe.net"))
            .get();

    // only differs in case, so it's a noop unless update-on-noop is set
    private static final RpslObject PAULETH_PALTHEN_CASE_CHANGED = RpslObject.parse(
            PAULETH_PALTHEN.toString().replace("Singel 258", "singel 258"));

    @Autowired private WhoisObjectMapper whoisObjectMapper;
    @Autowired private MailSenderStub mailSenderStub;

    @BeforeAll
    public static void setupApiProperties() {
        System.setProperty("ipranges.trusted", "127.0.0.1,::1");
        System.setProperty("oidc.auth.enable", "true");
    }

    @AfterAll
    public static void resetApiProperties() {
        System.clearProperty("ipranges.trusted");
        System.clearProperty("oidc.auth.enable");
    }

    @BeforeEach
    public void setup() {
        databaseHelper.addObject("person: Test Person\nnic-hdl: TP1-TEST");
        databaseHelper.insertUser(User.createWithPlainTextPassword("db_e2e_1", "zoh", ObjectType.PERSON));
        databaseHelper.addObject(OWNER_MNT);
        databaseHelper.updateObject(TEST_PERSON);
    }

    @Test
    public void override_without_password_with_oidc_succeeds() {
        assertCreatePersonSucceeds("reason {notify=false}", "db_e2e_1");
    }

    @Test
    public void create_then_delete_person_without_password_with_oidc_succeeds() {
        assertCreatePersonSucceeds("reason {notify=false}", "db_e2e_1");

        assertDeletePersonSucceeds("reason {notify=false}", "db_e2e_1");
    }

    @Test
    public void override_without_password_and_without_oidc_fails() {
        assertCreatePersonFails("reason", null);
    }

    @Test
    public void override_without_password_with_valid_oidc_but_not_in_override_users_fails() {
        // db_e2e_2@ripe.net has a valid OIDC session, but is not in the override_users table
        assertCreatePersonFails("reason", "db_e2e_2");
    }

    @Test
    public void override_correct_password_without_oidc_succeeds() {
        assertCreatePersonSucceeds("db_e2e_1,zoh,reason {notify=false}", null);
    }

    @Test
    public void override_without_password_with_oidc_but_object_type_not_allowed_fails() {
        databaseHelper.insertUser(User.createWithPlainTextPassword("db_e2e_2", "zoh", ObjectType.ROLE));

        assertCreatePersonFails("db_e2e_2,,reason", "db_e2e_2");
    }

    @Test
    public void syncupdates_delete_person_without_password_matching_oidc_succeeds() {
        databaseHelper.addObject(PAULETH_PALTHEN);

        final String response = syncupdatesDeletePerson("reason {notify=false}", "db_e2e_1");

        assertThat(response, containsString("Delete SUCCEEDED: [person] PP1-TEST   Pauleth Palthen"));
        assertThat(response, containsString("Authorisation override used"));
        assertThrows(EmptyResultDataAccessException.class, () -> databaseHelper.lookupObject(ObjectType.PERSON, "PP1-TEST"));
    }

    @Test
    public void syncupdates_delete_person_without_password_and_without_oidc_fails() {
        databaseHelper.addObject(PAULETH_PALTHEN);

        final String response = syncupdatesDeletePerson("reason {notify=false}", null);

        assertThat(response, containsString("Delete FAILED: [person] PP1-TEST   Pauleth Palthen"));
        assertThat(response, containsString("Override authentication failed"));
        assertThat(databaseHelper.lookupObject(ObjectType.PERSON, "PP1-TEST").getKey().toString(), is("PP1-TEST"));
    }

    @Test
    public void override_without_password_and_without_options_succeeds() {
        assertCreatePersonSucceeds("some longer reason", "db_e2e_1");
    }

    @Test
    public void syncupdates_override_without_password_and_without_options_succeeds() {
        final String response = syncupdates(PAULETH_PALTHEN.toString(), "some longer reason", "db_e2e_1");

        assertThat(response, containsString("Create SUCCEEDED: [person] PP1-TEST   Pauleth Palthen"));
        assertThat(response, containsString("Authorisation override used"));
    }

    @Test
    public void override_without_password_options_only_fails() {
        assertCreatePersonFails("{notify=false}", "db_e2e_1");
    }

    @Test
    public void override_without_password_multiple_options_only_fails() {
        // the comma inside the options must not be mistaken for username,password
        assertCreatePersonFails("{skip-last-modified=true,notify=false}", "db_e2e_1");
    }

    @Test
    public void syncupdates_override_without_password_options_only_fails() {
        final String response = syncupdates(PAULETH_PALTHEN.toString(), "{notify=false}", "db_e2e_1");

        assertThat(response, containsString("Create FAILED: [person] PP1-TEST   Pauleth Palthen"));
        assertThat(response, containsString("Override authentication failed"));
        assertThrows(EmptyResultDataAccessException.class, () -> databaseHelper.lookupObject(ObjectType.PERSON, "PP1-TEST"));
    }

    @Test
    public void override_without_password_skip_last_modified() {
        createAndUpdatePersonTenDaysLater("reason {skip-last-modified=true}");

        assertThat(lookupPersonAttribute(AttributeType.CREATED), is("2001-02-04T17:00:00Z"));
        assertThat(lookupPersonAttribute(AttributeType.LAST_MODIFIED), is("2001-02-04T17:00:00Z"));
    }

    @Test
    public void override_without_password_explicit_not_skip_last_modified() {
        createAndUpdatePersonTenDaysLater("reason {skip-last-modified=false}");

        assertThat(lookupPersonAttribute(AttributeType.CREATED), is("2001-02-04T17:00:00Z"));
        assertThat(lookupPersonAttribute(AttributeType.LAST_MODIFIED), is("2001-02-14T17:00:00Z"));
    }

    @Test
    public void override_without_password_multiple_options() {
        // options are separated by a comma, which must not be mistaken for username,password
        createAndUpdatePersonTenDaysLater("reason {skip-last-modified=true,notify=false}");

        assertThat(lookupPersonAttribute(AttributeType.LAST_MODIFIED), is("2001-02-04T17:00:00Z"));
        assertThat(mailSenderStub.anyMoreMessages(), is(false));
    }

    @Test
    public void syncupdates_override_without_password_update_on_noop_false() {
        databaseHelper.addObject(PAULETH_PALTHEN);

        final String response = syncupdates(PAULETH_PALTHEN_CASE_CHANGED.toString(), "reason {update-on-noop=false}", "db_e2e_1");

        assertThat(response, containsString("Submitted object identical to database object"));
        assertThat(response, containsString("Authorisation override used"));
        assertThat(lookupPersonAttribute(AttributeType.ADDRESS), is("Singel 258"));
    }

    @Test
    public void syncupdates_override_without_password_update_on_noop_true() {
        databaseHelper.addObject(PAULETH_PALTHEN);

        final String response = syncupdates(PAULETH_PALTHEN_CASE_CHANGED.toString(), "reason {update-on-noop=true}", "db_e2e_1");

        assertThat(response, containsString("Modify SUCCEEDED: [person] PP1-TEST   Pauleth Palthen"));
        assertThat(response, containsString("Authorisation override used"));
        assertThat(response, not(containsString("Submitted object identical to database object")));
        assertThat(lookupPersonAttribute(AttributeType.ADDRESS), is("singel 258"));
    }

    @Test
    public void syncupdates_override_without_password_notify_false() {
        final String response = syncupdates(PAULETH_PALTHEN_WITH_NOTIFY.toString(), "reason {notify=false}", "db_e2e_1");

        assertThat(response, containsString("Create SUCCEEDED: [person] PP1-TEST   Pauleth Palthen"));
        assertThat(response, containsString("Authorisation override used"));
        assertThat(mailSenderStub.anyMoreMessages(), is(false));
    }

    @Test
    public void syncupdates_override_without_password_notify_true() throws Exception {
        final String response = syncupdates(PAULETH_PALTHEN_WITH_NOTIFY.toString(), "reason {notify=true}", "db_e2e_1");

        assertThat(response, containsString("Create SUCCEEDED: [person] PP1-TEST   Pauleth Palthen"));
        assertThat(response, containsString("Authorisation override used"));
        assertThat(mailSenderStub.getMessage("notify_test@ripe.net"), is(notNullValue()));
        assertThat(mailSenderStub.anyMoreMessages(), is(false));
    }

    @Test
    public void syncupdates_override_without_password_invalid_oidc() {
        final String response = syncupdates(PAULETH_PALTHEN.toString(), "reason {oid=11111}", "db_e2e_1");

        assertThat(response, containsString("Create FAILED: [person] PP1-TEST   Pauleth Palthen"));
        assertThat(response, containsString("Original object with id 11111 specified in override not found"));
    }

    // Helper methods

    private void createAndUpdatePersonTenDaysLater(final String override) {
        final LocalDateTime created = LocalDateTime.parse("2001-02-04T17:00:00");
        setTime(created);
        assertOverrideUsed(createPerson(PAULETH_PALTHEN_WITH_NOTIFY, "reason {notify=false}", "db_e2e_1"));

        final RpslObject updated = new RpslObjectBuilder(PAULETH_PALTHEN_WITH_NOTIFY)
                .addAttributeSorted(new RpslAttribute(AttributeType.REMARKS, "updated"))
                .get();

        setTime(created.plusDays(10));
        assertOverrideUsed(updatePerson(updated, override, "db_e2e_1"));
    }

    private String lookupPersonAttribute(final AttributeType attributeType) {
        return databaseHelper.lookupObject(ObjectType.PERSON, "PP1-TEST").getValueForAttribute(attributeType).toString();
    }

    private void assertCreatePersonSucceeds(final String override, final String oidcUser) {
        assertOverrideUsed(createPerson(PAULETH_PALTHEN, override, oidcUser));
    }

    private void assertDeletePersonSucceeds(final String override, final String oidcUser) {
        assertOverrideUsed(deletePerson(override, oidcUser));
        assertThrows(EmptyResultDataAccessException.class, () -> databaseHelper.lookupObject(ObjectType.PERSON, "PP1-TEST"));
    }

    private void assertOverrideUsed(final Response response) {
        assertThat(response.getStatus(), is(Response.Status.OK.getStatusCode()));
        final WhoisResources whoisResources = response.readEntity(WhoisResources.class);
        assertThat(whoisResources.getErrorMessages().getFirst().getText(), is("Authorisation override used"));
        assertThat(whoisResources.getWhoisObjects(), hasSize(1));
    }

    private void assertCreatePersonFails(final String override, final String oidcUser) {
        final Response response = createPerson(PAULETH_PALTHEN, override, oidcUser);

        assertThat(response.getStatus(), is(Response.Status.UNAUTHORIZED.getStatusCode()));
        final WhoisResources whoisResources = response.readEntity(WhoisResources.class);
        RestTest.assertErrorCount(whoisResources, 1);
        RestTest.assertErrorMessage(whoisResources, 0, "Error", "Override authentication failed");
        assertThrows(EmptyResultDataAccessException.class, () -> databaseHelper.lookupObject(ObjectType.PERSON, "PP1-TEST"));
    }

    private Response createPerson(final RpslObject person, final String override, final String oidcUser) {
        return request("whois/test/person?override=" + encode(override), MediaType.APPLICATION_XML, oidcUser)
                .post(map(person));
    }

    private Response updatePerson(final RpslObject person, final String override, final String oidcUser) {
        return request("whois/test/person/PP1-TEST?override=" + encode(override), MediaType.APPLICATION_XML, oidcUser)
                .put(map(person));
    }

    private Entity<WhoisResources> map(final RpslObject rpslObject) {
        return Entity.entity(whoisObjectMapper.mapRpslObjects(FormattedClientAttributeMapper.class, rpslObject), MediaType.APPLICATION_XML);
    }

    private Response deletePerson(final String override, final String oidcUser) {
        return request("whois/test/person/PP1-TEST?override=" + encode(override), MediaType.APPLICATION_XML, oidcUser).delete();
    }

    private String syncupdatesDeletePerson(final String override, final String oidcUser) {
        return syncupdates(databaseHelper.lookupObject(ObjectType.PERSON, "PP1-TEST") + "delete: no longer needed\n", override, oidcUser);
    }

    private String syncupdates(final String content, final String override, final String oidcUser) {
        final String data = content + "override: " + override + "\n";

        return request("whois/syncupdates/test", MediaType.TEXT_PLAIN, oidcUser)
                .post(Entity.entity("DATA=" + SyncUpdateUtils.encode(data), MediaType.APPLICATION_FORM_URLENCODED))
                .readEntity(String.class);
    }

    private Invocation.Builder request(final String path, final String mediaType, final String oidcUser) {
        final Invocation.Builder request = SecureRestTest.target(getSecurePort(), path)
                .request(mediaType);

        if (oidcUser != null) {
            request.header(HttpHeaders.AUTHORIZATION, getBearerTokenForOidc(oidcUser));
        }

        return request;
    }
}
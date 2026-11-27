package net.ripe.db.whois.common.grs;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.MapperFeature;
import tools.jackson.databind.ObjectMapper;
import net.ripe.db.whois.common.rpsl.ObjectType;
import org.apache.commons.io.IOUtils;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.charset.Charset;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;

import static net.ripe.db.whois.common.domain.CIString.ciString;

public class AuthoritativeResourceJsonLoaderTest {

    static Logger logger = LoggerFactory.getLogger(AuthoritativeResourceJsonLoaderTest.class);

    private static final ObjectMapper OBJECT_MAPPER = JsonMapper.builder()
            .enable(MapperFeature.ALLOW_FINAL_FIELDS_AS_MUTATORS)
            .build();



    @Test
    public void load() throws IOException {
        final AuthoritativeResource authoritativeResource = new AuthoritativeResourceJsonLoader(logger).load(
                OBJECT_MAPPER.readValue(IOUtils.toString(getClass().getResourceAsStream("/grs/rirstats.json"), Charset.defaultCharset()), JsonNode.class)
        );

        assertThat(authoritativeResource.isMaintainedInRirSpace(ObjectType.AUT_NUM, ciString("AS7")), is(true));
        assertThat(authoritativeResource.isMaintainedInRirSpace(ObjectType.AUT_NUM, ciString("AS1877")), is(true));
        assertThat(authoritativeResource.isMaintainedInRirSpace(ObjectType.AUT_NUM, ciString("AS2849")), is(true));

        assertThat(authoritativeResource.isMaintainedInRirSpace(ObjectType.INETNUM, ciString("2.0.0.0-2.15.255.255")), is(true));
        assertThat(authoritativeResource.isMaintainedInRirSpace(ObjectType.INETNUM, ciString("2.56.168.0-2.56.171.255")), is(true));
        assertThat(authoritativeResource.isMaintainedInRirSpace(ObjectType.INETNUM, ciString("5.44.248.0-5.44.255.255")), is(true));
        assertThat(authoritativeResource.isMaintainedInRirSpace(ObjectType.INETNUM, ciString("13.116.0.0-13.123.255.255")), is(true));

        assertThat(authoritativeResource.isMaintainedInRirSpace(ObjectType.INET6NUM, ciString("2001:600::/32")), is(true));
        assertThat(authoritativeResource.isMaintainedInRirSpace(ObjectType.INET6NUM, ciString("2001:678::/48")), is(true));
        assertThat(authoritativeResource.isMaintainedInRirSpace(ObjectType.INET6NUM, ciString("2001:678:1::/48")), is(true));
        assertThat(authoritativeResource.isMaintainedInRirSpace(ObjectType.INET6NUM, ciString("2001:601::/32")), is(true));
    }

}

package net.ripe.db.nrtm4.client.client;

import net.ripe.db.whois.common.rpsl.RpslObject;
import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;

public class RpslObjectDeserializer extends ValueDeserializer<RpslObject> {

    @Override
    public RpslObject deserialize(final JsonParser jsonParser, final DeserializationContext deserializationContext) throws JacksonException {
        return RpslObject.parse(jsonParser.getString());
    }
}
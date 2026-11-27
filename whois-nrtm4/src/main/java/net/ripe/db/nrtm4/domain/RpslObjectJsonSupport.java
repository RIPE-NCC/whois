package net.ripe.db.nrtm4.domain;

import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonGenerator;
import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueDeserializer;
import tools.jackson.databind.ValueSerializer;

import net.ripe.db.whois.common.rpsl.RpslObject;



public class RpslObjectJsonSupport {

    static class Serializer extends ValueSerializer<RpslObject> {

        @Override
        public void serialize(final RpslObject rpslObject, final JsonGenerator jsonGenerator, final SerializationContext serializerProvider) {
            jsonGenerator.writeString(rpslObject.toString());
        }

    }

    static class Deserializer extends ValueDeserializer<RpslObject> {

        @Override
        public RpslObject deserialize(final JsonParser jsonParser, final DeserializationContext deserializationContext) throws JacksonException {
            return RpslObject.parse(jsonParser.getText());
        }

    }

}

package net.ripe.db.whois.api.rest.marshal;

import com.fasterxml.jackson.annotation.JsonInclude;
import net.ripe.db.whois.api.rest.client.StreamingException;
import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonGenerator;
import tools.jackson.core.util.DefaultPrettyPrinter;
import tools.jackson.core.util.Separators;
import tools.jackson.databind.MapperFeature;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.cfg.EnumFeature;
import tools.jackson.databind.introspect.AnnotationIntrospectorPair;
import tools.jackson.databind.introspect.JacksonAnnotationIntrospector;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.module.jakarta.xmlbind.JakartaXmlBindAnnotationIntrospector;

import java.io.OutputStream;
import java.util.Collection;
import java.util.List;
import java.util.Set;

public class StreamingMarshalJson implements StreamingMarshal {

    public static final JsonInclude.Value EMPTY_COLLECTION_EXCLUDED =
            JsonInclude.Value.construct(JsonInclude.Include.NON_EMPTY, JsonInclude.Include.NON_NULL);

    public static final JsonMapper OBJECT_MAPPER = JsonMapper.builder()
            .enable(SerializationFeature.INDENT_OUTPUT)
            .disable(EnumFeature.WRITE_ENUMS_USING_TO_STRING)
            .disable(EnumFeature.READ_ENUMS_USING_TO_STRING)
            .disable(MapperFeature.SORT_PROPERTIES_ALPHABETICALLY)
            .disable(SerializationFeature.WRAP_ROOT_VALUE)
            .defaultPrettyPrinter(new DefaultPrettyPrinter()
                    .withSeparators(Separators.createDefaultInstance()
                            .withObjectNameValueSpacing(Separators.Spacing.BOTH)))
            // Jackson 2 behaviour: drop nulls, keep ""
            .changeDefaultPropertyInclusion(incl -> incl
                    .withValueInclusion(JsonInclude.Include.NON_NULL)
                    .withContentInclusion(JsonInclude.Include.NON_NULL))
            // replacement for WRITE_EMPTY_JSON_ARRAYS=false: drop empty lists only
            // (overrides match the declared field type exactly, so list each one used)
            .withConfigOverride(List.class, o -> o.setInclude(EMPTY_COLLECTION_EXCLUDED))
            .withConfigOverride(Collection.class, o -> o.setInclude(EMPTY_COLLECTION_EXCLUDED))
            .withConfigOverride(Set.class, o -> o.setInclude(EMPTY_COLLECTION_EXCLUDED))
            .annotationIntrospector(new AnnotationIntrospectorPair(
                    new JacksonAnnotationIntrospector(),
                    new JakartaXmlBindAnnotationIntrospector()))
            .build();


    // Keep Jackson 2 style "name" : "value" output
    private static final DefaultPrettyPrinter PRETTY_PRINTER = new DefaultPrettyPrinter()
            .withSeparators(Separators.createDefaultInstance()
                    .withObjectNameValueSpacing(Separators.Spacing.BOTH));

    private final JsonGenerator generator;

    StreamingMarshalJson(final OutputStream outputStream) {
        try {
            this.generator = OBJECT_MAPPER.writer().createGenerator(outputStream);
        } catch (JacksonException e) {
            throw new StreamingException(e);
        }
    }

    @Override
    public void open() {
        try {
            generator.writeStartObject();
        } catch (JacksonException e) {
            throw new StreamingException(e);
        }
    }

    @Override
    public void close() {
        try {
            generator.close();
        } catch (JacksonException e) {
            throw new StreamingException(e);
        }
    }

    @Override
    public void startArray(final String name) {
        try {
            generator.writeName(name);
            generator.writeStartArray();
        } catch (JacksonException e) {
            throw new StreamingException(e);
        }
    }

    @Override
    public void endArray() {
        try {
            generator.writeEndArray();
        } catch (JacksonException e) {
            throw new StreamingException(e);
        }
    }

    @Override
    public void start(final String name) {
        try {
            generator.writeObjectPropertyStart(name);
        } catch (JacksonException e) {
            throw new StreamingException(e);
        }
    }

    @Override
    public void end(final String name) {
        try {
            generator.writeEndObject();
        } catch (JacksonException e) {
            throw new StreamingException(e);
        }
    }

    @Override
    public <T> void writeArray(final T t) {
        try {
            generator.writePOJO(t);
            generator.flush();
        } catch (JacksonException e) {
            throw new StreamingException(e);
        }
    }

    @Override
    public <T> void write(final String name, final T t) {
        try {
            generator.writePOJOProperty(name, t);
            generator.flush();
        } catch (JacksonException e) {
            throw new StreamingException(e);
        }
    }

    @Override
    public <T> void singleton(final T t) {
        try {
            generator.writePOJO(t);
            generator.close();
        } catch (JacksonException e) {
            throw new StreamingException(e);
        }
    }
}
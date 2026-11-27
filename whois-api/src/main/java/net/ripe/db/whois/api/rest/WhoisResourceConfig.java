package net.ripe.db.whois.api.rest;


import net.ripe.db.whois.api.httpserver.StreamReadExceptionMapper;
import org.glassfish.jersey.CommonProperties;
import tools.jackson.core.util.DefaultPrettyPrinter;
import tools.jackson.core.util.Separators;
import tools.jackson.databind.MapperFeature;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.cfg.EnumFeature;
import tools.jackson.databind.introspect.AnnotationIntrospectorPair;
import tools.jackson.databind.introspect.JacksonAnnotationIntrospector;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.jakarta.rs.json.JacksonJsonProvider;
import tools.jackson.module.jakarta.xmlbind.JakartaXmlBindAnnotationIntrospector;
import jakarta.ws.rs.ext.MessageBodyWriter;
import net.ripe.db.whois.api.autocomplete.AutocompleteService;
import net.ripe.db.whois.api.fulltextsearch.FullTextSearchService;
import net.ripe.db.whois.api.healthcheck.HealthCheckService;
import net.ripe.db.whois.api.httpserver.ClientCertificateService;
import net.ripe.db.whois.api.httpserver.DefaultExceptionMapper;
import net.ripe.db.whois.api.rest.domain.WhoisResources;
import org.glassfish.jersey.jaxb.internal.JaxbMessagingBinder;
import org.glassfish.jersey.media.multipart.MultiPartFeature;
import org.glassfish.jersey.message.DeflateEncoder;
import org.glassfish.jersey.message.GZipEncoder;
import org.glassfish.jersey.server.ResourceConfig;
import org.glassfish.jersey.server.filter.EncodingFilter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public class WhoisResourceConfig extends ResourceConfig {

    @Autowired
    public WhoisResourceConfig(
                final WhoisRestService whoisRestService,
                final WhoisSearchService whoisSearchService,
                final WhoisVersionService whoisVersionService,
                final SyncUpdatesService syncUpdatesService,
                final WhoisMetadata whoisMetadata,
                final GeolocationService geolocationService,
                final AbuseContactService abuseContactService,
                final AutocompleteService autocompleteService,
                final ReferencesService referencesService,
                final DefaultExceptionMapper defaultExceptionMapper,
                final StreamReadExceptionMapper streamReadExceptionMapper,
                final DomainObjectService domainObjectService,
                final FullTextSearchService fullTextSearch,
                final BatchUpdatesService batchUpdatesService,
                final HealthCheckService healthCheckService,
                final ClientCertificateService clientCertificateService) {

        property(CommonProperties.FEATURE_AUTO_DISCOVERY_DISABLE_SERVER, true);

        EncodingFilter.enableFor(this, GZipEncoder.class);
        EncodingFilter.enableFor(this, DeflateEncoder.class);
        register(MultiPartFeature.class);
        register(whoisRestService);
        register(whoisSearchService);
        register(whoisVersionService);
        register(syncUpdatesService);
        register(whoisMetadata);
        register(geolocationService);
        register(abuseContactService);
        register(autocompleteService);
        register(referencesService);
        register(defaultExceptionMapper);
        register(streamReadExceptionMapper);
        register(domainObjectService);
        register(fullTextSearch);
        register(batchUpdatesService);
        register(healthCheckService);
        register(clientCertificateService);
        register(new CacheControlFilter());
        register(new HttpBasicAuthResponseFilter());

        final JsonMapper objectMapper = JsonMapper.builder()
                .annotationIntrospector(new AnnotationIntrospectorPair(
                        new JacksonAnnotationIntrospector(),
                        new JakartaXmlBindAnnotationIntrospector()))
                .disable(EnumFeature.WRITE_ENUMS_USING_TO_STRING)
                .disable(EnumFeature.READ_ENUMS_USING_TO_STRING)
                .enable(SerializationFeature.INDENT_OUTPUT)
                .disable(SerializationFeature.WRAP_ROOT_VALUE)
                .disable(MapperFeature.SORT_PROPERTIES_ALPHABETICALLY)
                .defaultPrettyPrinter(new DefaultPrettyPrinter()
                        .withSeparators(Separators.createDefaultInstance()
                                .withObjectNameValueSpacing(Separators.Spacing.BOTH)))
                .build();

        register(new JacksonJsonProvider(objectMapper));

        final MessageBodyWriter<WhoisResources> customMessageBodyWriter = new WhoisResourcesPlainTextWriter();
        register(customMessageBodyWriter);

        register(new Utf8ResponseFilter());

        register(new JaxbMessagingBinder());
    }

}

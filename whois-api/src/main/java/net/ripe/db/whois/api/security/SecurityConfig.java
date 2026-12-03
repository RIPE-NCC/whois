package net.ripe.db.whois.api.security;

import com.nimbusds.jose.proc.JWSVerificationKeySelector;
import com.nimbusds.jose.proc.SecurityContext;
import com.nimbusds.jwt.proc.DefaultJWTProcessor;
import com.nimbusds.openid.connect.sdk.op.OIDCProviderMetadata;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import net.ripe.db.whois.api.security.auth.filter.OptionalApiKeyAuthFilter;
import net.ripe.db.whois.api.security.auth.filter.OptionalOAuthFilter;
import net.ripe.db.whois.api.security.auth.filter.OptionalOidcAuthFilter;
import net.ripe.db.whois.api.security.auth.provider.ApiKeyAuthProvider;
import net.ripe.db.whois.api.security.auth.provider.DefaultOauthAuthProvider;
import net.ripe.db.whois.api.security.auth.provider.OidcAuthProvider;
import net.ripe.db.whois.api.security.auth.validate.DefaultTokenValidator;
import net.ripe.db.whois.api.security.auth.validate.OidcTokenValidator;
import net.ripe.db.whois.common.oauth.ApiKeyAuthServiceClient;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.NullMarked;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.http.client.support.BasicAuthenticationInterceptor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configuration.WebSecurityCustomizer;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2AuthenticatedPrincipal;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.introspection.OAuth2IntrospectionException;
import org.springframework.security.oauth2.server.resource.introspection.OpaqueTokenIntrospector;
import org.springframework.security.oauth2.server.resource.introspection.SpringOpaqueTokenIntrospector;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.firewall.FirewalledRequest;
import org.springframework.security.web.firewall.HttpFirewall;
import org.springframework.security.web.firewall.RequestRejectedException;
import org.springframework.web.client.RestTemplate;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

import static net.ripe.db.whois.common.oauth.OAuthUtils.OAUTH_CUSTOM_AZP_PARAM;
import static net.ripe.db.whois.common.oauth.OAuthUtils.OAUTH_CUSTOM_EMAIL_PARAM;
import static net.ripe.db.whois.common.oauth.OAuthUtils.OAUTH_CUSTOM_UUID_PARAM;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private static final Logger LOGGER = LoggerFactory.getLogger(SecurityConfig.class);

    private final int connectTimeOutMs;

    private final int readTimeOutMs;

    SecurityConfig(@Value("${idp.connection.timeout.ms:10000}") final int connectTimeOutMs,
                   @Value("${idp.read.timeout.ms:60000}") final int readTimeOutMs){
        this.connectTimeOutMs = connectTimeOutMs;
        this.readTimeOutMs = readTimeOutMs;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(final HttpSecurity httpSecurity,
                                                   final AuthenticationManager authenticationManager,
                                                   @Value("${oidc.auth.enable:false}") final boolean isOidcEnabled,
                                                   @Value("${supported.oidc.session.client.ids:}") final String[] oidcClientIds) {

        return httpSecurity
                .anonymous(AbstractHttpConfigurer::disable) //Avoid AnonymousAuthenticationToken default behavior in case no filter match
                .csrf(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/**").permitAll()
                        .anyRequest().permitAll())
                .addFilterBefore(
                        new OptionalApiKeyAuthFilter(authenticationManager),
                        UsernamePasswordAuthenticationFilter.class)
                .addFilterAfter(
                        new OptionalOidcAuthFilter(authenticationManager, isOidcEnabled, oidcClientIds),
                        OptionalApiKeyAuthFilter.class)
                .addFilterAfter(
                        new OptionalOAuthFilter(authenticationManager),
                        OptionalOidcAuthFilter.class).build();
    }

    @Bean
    public AuthenticationManager authenticationManager(final List<AuthenticationProvider> providers) {
        return new ProviderManager(providers);
    }

    @Bean
    public @NonNull JwtDecoder jwtDecoder(final OidcConfigurationProvider oidcProvider,
                                                @Value("${keycloak.idp.client:}") final String whoisKeycloakId) {
        return new JwtDecoder() {
            private volatile NimbusJwtDecoder delegate;

            @Override
            @NullMarked
            public Jwt decode(final String token) throws JwtException {
                return resolve().decode(token);
            }

            private JwtDecoder resolve() {
                NimbusJwtDecoder d = delegate;
                if (d == null) {
                    synchronized (this) {
                        d = delegate;
                        if (d == null) {
                            try {
                                d = getJwtDecoder(oidcProvider.getOidcConfigurationOrInitialise(), whoisKeycloakId);
                            } catch (final RuntimeException e) {
                                LOGGER.warn("JWT decoding not available: {}", e.getMessage());
                                throw new JwtException("JWT decoding is not available", e);
                            }
                            delegate = d;
                        }
                    }
                }
                return d;
            }
        };
    }

    @Bean
    public DefaultTokenValidator defaultTokenValidator(@Value("${apikey.max.scope:10}") final int maxScopes,
                                                 @Value("${oauth.token.introspection:false}") final boolean shouldUseTokenInspector,
                                                 final OpaqueTokenIntrospector tokenIntrospector,
                                                 final JwtDecoder jwtDecoder) {
        return new DefaultTokenValidator(
                maxScopes,
                shouldUseTokenInspector,
                jwtDecoder,
                tokenIntrospector
        );
    }

    @Bean
    public OidcTokenValidator oidcTokenValidator(@Value("${oauth.token.introspection:false}") final boolean shouldUseTokenInspector,
                                                 final OpaqueTokenIntrospector tokenIntrospector,
                                                 final JwtDecoder jwtDecoder) {
        return new OidcTokenValidator(
                shouldUseTokenInspector,
                jwtDecoder,
                tokenIntrospector
        );
    }

    // Different providers for different authentication methods
    @Bean
    public ApiKeyAuthProvider apiKeyAuthProvider(final DefaultTokenValidator defaultTokenValidator,
                                                 final ApiKeyAuthServiceClient apiKeyAuthServiceClient) {
        return new ApiKeyAuthProvider(
                defaultTokenValidator,
                apiKeyAuthServiceClient
        );
    }

    @Bean
    public DefaultOauthAuthProvider oauthAuthProvider(final DefaultTokenValidator defaultTokenValidator) {
        return new DefaultOauthAuthProvider(defaultTokenValidator);
    }


    @Bean
    public OidcAuthProvider oidcAuthProvider(final OidcTokenValidator oidcTokenValidator) {
        return new OidcAuthProvider(oidcTokenValidator);
    }

    // Spring Security firewall restrictions are disabled to avoid conflicting URI validation.
    @Bean
    public HttpFirewall permissiveFirewall() {
        return new HttpFirewall() {

            @Override
            public FirewalledRequest getFirewalledRequest(HttpServletRequest request) throws RequestRejectedException {
                return new FirewalledRequest(request) {
                    @Override
                    public void reset() {
                    }
                };
            }

            @Override
            public HttpServletResponse getFirewalledResponse(HttpServletResponse response) {
                return response;
            }
        };
    }

    @Bean
    public WebSecurityCustomizer webSecurityCustomizer(HttpFirewall httpFirewall) {
        return web -> web.httpFirewall(httpFirewall);
    }

    @Bean
    public OpaqueTokenIntrospector tokenIntrospector(final ObjectProvider<OidcConfigurationProvider> oidcProvider,
                                                     @Value("${keycloak.idp.client:}") final String whoisKeycloakId,
                                                     @Value("${keycloak.idp.password:}")  final String keycloakPassword) {
        //Created a wrapper for the OpaqueTokenIntrospector so if oidcProvider is not initialised, it will not break
        return new OpaqueTokenIntrospector() {
            private volatile OpaqueTokenIntrospector delegate;

            @Override
            @NullMarked
            public OAuth2AuthenticatedPrincipal introspect(final String token) {
                return resolve().introspect(token);
            }

            private OpaqueTokenIntrospector resolve() {
                OpaqueTokenIntrospector d = delegate;
                if (d == null) {
                    synchronized (this) {
                        d = delegate;
                        if (d == null) {
                            try {
                                d = getTokenIntrospector(oidcProvider.getObject(), whoisKeycloakId, keycloakPassword);
                            } catch (final RuntimeException e) {
                                LOGGER.warn("Token introspection not available: {}", e.getMessage());
                                throw new OAuth2IntrospectionException("Token introspection is not available", e);
                            }
                            delegate = d;
                        }
                    }
                }
                return d;
            }
        };
    }

    private NimbusJwtDecoder getJwtDecoder(final OidcConfigurationProvider.OidcConfigurationRecord configuration,
                                           final String whoisKeycloakId) {
        if (configuration == null || configuration.oidcProviderMetadata() == null || configuration.jwkSource() == null) {
            throw new IllegalStateException("OIDC configuration not initialized");
        }
        final OIDCProviderMetadata oidcProviderMetadata = configuration.oidcProviderMetadata();
        final DefaultJWTProcessor<SecurityContext> processor = getProcessor(configuration, oidcProviderMetadata);

        final NimbusJwtDecoder decoder = new NimbusJwtDecoder(processor);

        // --- Combine all validators ---
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                getRequiredClaimsValidator(),
                JwtValidators.createDefaultWithIssuer(oidcProviderMetadata.getIssuer().toString()),
                getIatValidator(),
                getJwtAudienceValidator(whoisKeycloakId)
        ));
        return decoder;
    }

    private OpaqueTokenIntrospector getTokenIntrospector(final OidcConfigurationProvider oidcProvider,
                                                                          final String clientId,
                                                                          final String clientPassword) {
        final OIDCProviderMetadata metadata = oidcProvider.getMetadataOrInitOidcConfiguration();
        if (metadata == null) {
            throw new IllegalStateException("OIDC metadata not initialized");
        }

        final RestTemplate restTemplate = createRestTemplate();
        restTemplate.getInterceptors().add(new BasicAuthenticationInterceptor(clientId, clientPassword));

        final String tokenInspectionEndpoint = metadata.getIntrospectionEndpointURI().toString();

        return new SpringOpaqueTokenIntrospector(
                tokenInspectionEndpoint,
                restTemplate);
    }

    private OAuth2TokenValidator<Jwt> getIatValidator() {
        // --- IAT validation (no future-issued tokens) ---
        return jwt -> {
            Instant iat = jwt.getIssuedAt();

            if (iat == null || iat.isAfter(Instant.now())) {
                return OAuth2TokenValidatorResult.failure(
                        new OAuth2Error("invalid_token", "Token issued in future", null));
            }

            return OAuth2TokenValidatorResult.success();
        };
    }

    private OAuth2TokenValidator<Jwt> getRequiredClaimsValidator() {
        return jwt -> {
            final List<String> missing = new ArrayList<>();

            if (jwt.getClaim(OAUTH_CUSTOM_UUID_PARAM) == null) missing.add(OAUTH_CUSTOM_UUID_PARAM);
            if (jwt.getClaim(OAUTH_CUSTOM_EMAIL_PARAM) == null) missing.add(OAUTH_CUSTOM_EMAIL_PARAM);
            if (jwt.getClaim(OAUTH_CUSTOM_AZP_PARAM) == null) missing.add(OAUTH_CUSTOM_AZP_PARAM);

            if (!missing.isEmpty()) {
                return OAuth2TokenValidatorResult.failure(
                        new OAuth2Error(
                                "invalid_token",
                                "Missing claims: " + String.join(", ", missing),
                                null));
            }

            return OAuth2TokenValidatorResult.success();
        };
    }

    private static @NonNull OAuth2TokenValidator<Jwt> getJwtAudienceValidator(final String clientId) {
        // Destination of the token. In our case it is always whois
        return token -> {
            final List<String> audiences = token.getAudience(); // maps the "aud" claim

            if (audiences != null && audiences.contains(clientId)) {
                return OAuth2TokenValidatorResult.success();
            }

            OAuth2Error error = new OAuth2Error(
                    "invalid_token",
                    "Session cannot be used because it was created for a different application or environment",
                    null
            );
            return OAuth2TokenValidatorResult.failure(error);
        };
    }

    private static @NonNull DefaultJWTProcessor<SecurityContext> getProcessor(final OidcConfigurationProvider.OidcConfigurationRecord configuration, final OIDCProviderMetadata oidcProviderMetadata) {
        // --- Signature: algorithms from the IdP metadata, keys from the cached JWK source ---
        final DefaultJWTProcessor<SecurityContext> processor = new DefaultJWTProcessor<>();
        processor.setJWSKeySelector(new JWSVerificationKeySelector<>(
                new HashSet<>(oidcProviderMetadata.getIDTokenJWSAlgs()), configuration.jwkSource()));
        // Claims are validated by the Spring validators below, so the Nimbus claims check is a no-op
        processor.setJWTClaimsSetVerifier((claims, context) -> { });
        return processor;
    }

    private RestTemplate createRestTemplate() {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(this.connectTimeOutMs);
        requestFactory.setReadTimeout(this.readTimeOutMs);
        return new RestTemplate(requestFactory);
    }
}

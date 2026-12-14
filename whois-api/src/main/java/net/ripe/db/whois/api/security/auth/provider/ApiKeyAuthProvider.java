package net.ripe.db.whois.api.security.auth.provider;

import jakarta.annotation.Nullable;
import net.ripe.db.whois.api.security.auth.AccessTokenValidationException;
import net.ripe.db.whois.api.security.auth.token.ApiKeyAuthenticationToken;
import net.ripe.db.whois.api.security.auth.validate.DefaultTokenValidator;
import net.ripe.db.whois.common.oauth.APIKeySession;
import net.ripe.db.whois.common.oauth.ApiKeyAuthServiceClient;
import net.ripe.db.whois.update.domain.Update;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;

import static net.ripe.db.whois.api.security.auth.provider.DefaultOauthAuthProvider.buildSession;

public class ApiKeyAuthProvider implements AuthenticationProvider {

    private static final Logger LOGGER = LoggerFactory.getLogger(ApiKeyAuthProvider.class);

    private final ApiKeyAuthServiceClient apiKeyAuthServiceClient;

    private final DefaultTokenValidator defaultTokenValidator;
    public ApiKeyAuthProvider(final DefaultTokenValidator defaultTokenValidator,
                              final ApiKeyAuthServiceClient apiKeyAuthServiceClient) {
        this.defaultTokenValidator = defaultTokenValidator;
        this.apiKeyAuthServiceClient = apiKeyAuthServiceClient;
    }

    @Override
    public Authentication authenticate(final Authentication authentication) {
        final APIKeySession.Builder apiKeySessionBuilder = new APIKeySession.Builder();

        final ApiKeyAuthServiceClient.ApiKeyResult apiKeyResult = getAccessTokenFromApiKey(authentication);

        try {
            apiKeySessionBuilder.keyId(authentication.getName());
            if (apiKeyResult == null || !apiKeyResult.isValid()) {
                throw new AccessTokenValidationException("Invalid APIKEY");
            }
            final Jwt jwt = defaultTokenValidator.validate(apiKeyResult.token(), Update.EffectiveCredentialType.APIKEY);

            buildSession(apiKeySessionBuilder, jwt);
            final APIKeySession apiKeySession = apiKeySessionBuilder.build();

            return new ApiKeyAuthenticationToken(apiKeySession);
        } catch (AccessTokenValidationException e) {
            DefaultOauthAuthProvider.tryToBuildOAuthSession(apiKeyResult, apiKeySessionBuilder, e.getMessage());
            return new ApiKeyAuthenticationToken(apiKeySessionBuilder.build());
        } catch (Exception e) {
            LOGGER.error("APIKEY Authentication failed during validation, due to {}: {}", e.getClass().getName(), e.getMessage());
            DefaultOauthAuthProvider.tryToBuildOAuthSession(apiKeyResult, apiKeySessionBuilder, "Invalid APIKEY Token");
            return new ApiKeyAuthenticationToken(apiKeySessionBuilder.build());
        }
    }

    @Override
    public boolean supports(Class<?> authentication) {
        return UsernamePasswordAuthenticationToken.class.isAssignableFrom(authentication);
    }

    @Nullable
    private ApiKeyAuthServiceClient.ApiKeyResult getAccessTokenFromApiKey(Authentication authentication) {
        final String basicHeader = authentication.getDetails().toString();

        return apiKeyAuthServiceClient.validateApiKey(basicHeader, authentication.getName());
    }
}

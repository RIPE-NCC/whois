package net.ripe.db.whois.common.override;

import net.ripe.db.whois.common.credentials.OverrideCredential;
import net.ripe.db.whois.common.dao.UserDao;
import net.ripe.db.whois.common.domain.IpRanges;
import net.ripe.db.whois.common.domain.User;
import net.ripe.db.whois.common.ip.IpInterval;
import net.ripe.db.whois.common.oauth.AbstractOAuthSession;
import net.ripe.db.whois.common.oauth.OAuthUtils;
import net.ripe.db.whois.common.rpsl.ObjectType;
import net.ripe.db.whois.common.sso.UserSession;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.stereotype.Component;

@Component
public class OverrideCredentialValidator {

    private static final Logger LOGGER = LoggerFactory.getLogger(OverrideCredentialValidator.class);

    private final IpRanges ipRanges;

    private final UserDao userDao;

    public OverrideCredentialValidator(final IpRanges ipRanges,
                                       final UserDao userDao) {
        this.ipRanges = ipRanges;
        this.userDao = userDao;
    }

    public boolean isAllowedAndValid(final boolean isTrusted,
                                     final UserSession crowdSession,
                                     final AbstractOAuthSession oAuthSession,
                                     final User overrideUser,
                                     final ObjectType objectType) {
        if (overrideUser == null || overrideUser.getUsername() == null) {
            return false;
        }

        final UserSession userSession = OAuthUtils.getUserSession(crowdSession, oAuthSession);
        return isAllowedToUseOverride(isTrusted, userSession, overrideUser.getUsername().toString(), overrideUser.getHashedPassword().toString())
                && overrideUser.getObjectTypes().contains(objectType);
    }

    public boolean isAllowedToUseOverride(final String remoteAddress, final UserSession userSession, final String overrideUsername, final String hashedPassword) {
        return isAllowedToUseOverride(ipRanges.isTrusted(IpInterval.parse(remoteAddress)), userSession, overrideUsername, hashedPassword);
    }

    public boolean isValidOverride(final OverrideCredential.OverrideValues values, final UserSession userSession, final ObjectType objectType) throws EmptyResultDataAccessException {
        final User user = getAuthenticatedUser(values, userSession);
        return user != null && user.getObjectTypes().contains(objectType);
    }

    @Nullable
    public User getValidOverrideUser(final String override, final UserSession crowdSession, final AbstractOAuthSession oAuthSession) {
        final UserSession userSession = OAuthUtils.getUserSession(crowdSession, oAuthSession);

        try {
            return OverrideCredential.parse(override, userSession).getOverrideValues()
                    .map(values -> getAuthenticatedUser(values, userSession))
                    .orElse(null);
        } catch (EmptyResultDataAccessException e) {
            return null;
        } catch (Exception e) {
            LOGGER.warn("Unable to validate override user", e);
            return null;
        }
    }

    private boolean isAllowedToUseOverride(final boolean isTrusted, final UserSession userSession, final String overrideUsername, final String hashedPassword) {
        if(!isTrusted) {
            return false;
        }

        //If a password is available, do not check for usrSession
        if(!StringUtils.isEmpty(hashedPassword)) {
            return true;
        }

        //if the password is null, the user session is mandatory
        return userSession != null && isAllowedBySSO(userSession, overrideUsername);
    }

    private static boolean isAllowedBySSO(final UserSession userSession, final String overrideUsername) {
        return overrideUsername != null && overrideUsername.equalsIgnoreCase(OverrideCredential.getRipeUsername(userSession));
    }

    private static boolean isAuthenticated(final User user, final OverrideCredential.OverrideValues values, final UserSession userSession) {
        if (values.hasPassword()) {
            return user.isValidPassword(values.getPassword());
        }
        return userSession != null && userSession.isActive() && isAllowedBySSO(userSession, values.getUsername());
    }

    @Nullable
    private User getAuthenticatedUser(final OverrideCredential.OverrideValues values, final UserSession userSession) {
        final User user = userDao.getOverrideUser(values.getUsername());
        return isAuthenticated(user, values, userSession) ? user : null;
    }
}
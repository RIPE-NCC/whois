package net.ripe.db.whois.common.credentials;

import com.google.common.base.Splitter;
import net.ripe.db.whois.common.sso.UserSession;
import org.apache.commons.lang3.StringUtils;

import net.ripe.db.whois.common.concurrent.Immutable;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

@Immutable
public final class OverrideCredential implements Credential {
    private static final char SEPARATOR = ',';
    private static final String RIPE_DOMAIN = "@ripe.net";

    private static final Splitter OVERRIDE_SPLITTER = Splitter.on(SEPARATOR).trimResults().limit(3);

    private final String value;
    private final Optional<OverrideValues> overrideValues;

    private OverrideCredential(final String value, final Optional<OverrideValues> overrideValues) {
        this.value = value;
        this.overrideValues = overrideValues;
    }

    public Optional<OverrideValues> getOverrideValues() {
        return overrideValues;
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) return true;
        if (!(o instanceof OverrideCredential)) return false;
        final OverrideCredential that = (OverrideCredential) o;
        return Objects.equals(value, that.value) &&
                Objects.equals(overrideValues, that.overrideValues);
    }

    @Override
    public int hashCode() {
        return Objects.hash(value, overrideValues);
    }

    @Override
    public String toString() {
        if (overrideValues.isEmpty()){
            return "OverrideCredential{NOT_VALID}";
        }

        if (StringUtils.isBlank(overrideValues.get().getRemarks())){
            return String.format("OverrideCredential{%s,FILTERED}", overrideValues.get().getUsername());
        }

        return String.format("OverrideCredential{%s,FILTERED,%s}",
                overrideValues.get().getUsername(), overrideValues.get().getRemarks());
    }

    /**
     * Supported formats:
     * <ul>
     *   <li>username,password[,reason] - the username argument is ignored</li>
     *   <li>reason - the username argument is required, and must belong to an already authenticated user</li>
     * </ul>
     */
    public static OverrideCredential parse(final String value, @Nullable final UserSession userSession) {
        if (StringUtils.isBlank(value)) {
            return notValid(value);
        }

        return isWithPassword(value) ? parseWithPassword(value) : parseReasonOnly(value, userSession);
    }

    private static OverrideCredential parseWithPassword(final String value) {
        final List<String> values = OVERRIDE_SPLITTER.splitToList(value);

        final String username = values.get(0);
        final String password = values.get(1);
        final String remarks = values.size() > 2 ? values.get(2) : "";

        if (StringUtils.isEmpty(username) || StringUtils.isEmpty(password)) {
            return notValid(value);
        }

        return new OverrideCredential(value, Optional.of(new OverrideValues(username, password, remarks)));
    }

    private static OverrideCredential parseReasonOnly(final String value, final UserSession userSession) {
        final String username = getRipeUsername(userSession);
        final String reason = StringUtils.substringBefore(value, "{");

        if (username == null || StringUtils.isBlank(reason)) {
            return notValid(value);
        }

        return new OverrideCredential(value, Optional.of(new OverrideValues(username, null, value.trim())));
    }

    @Nullable
    public static String getRipeUsername(@Nullable final UserSession userSession) {
        final String email = userSession == null ? "" : StringUtils.trimToEmpty(userSession.getUsername());

        if (!email.toLowerCase(Locale.ROOT).endsWith(RIPE_DOMAIN)) {
            return null;
        }

        return StringUtils.trimToNull(email.substring(0, email.length() - RIPE_DOMAIN.length()));
    }

    private static OverrideCredential notValid(final String value) {
        return new OverrideCredential(value, Optional.empty());
    }

    @Immutable
    public static class OverrideValues {
        private final String username;
        private final String password;  // null when only a reason was supplied
        private final String remarks;

        public OverrideValues(final String username, final String password, final String remarks) {
            this.username = username;
            this.password = password;
            this.remarks = remarks;
        }

        public String getUsername() {
            return username;
        }

        public String getPassword() {
            return password;
        }

        public boolean hasPassword() {
            return password != null;
        }

        public String getRemarks() {
            return remarks;
        }

        @Override
        public boolean equals(final Object o) {
            if (this == o) return true;
            if (!(o instanceof OverrideValues)) return false;
            final OverrideValues that = (OverrideValues) o;
            return Objects.equals(username, that.username) &&
                    Objects.equals(password, that.password) &&
                    Objects.equals(remarks, that.remarks);
        }

        @Override
        public int hashCode() {
            return Objects.hash(username, password, remarks);
        }
    }

    // ignore commas inside the options, e.g. reason {notify=false,oid=1}
    private static boolean isWithPassword(final String value) {
        return StringUtils.substringBefore(value, "{").indexOf(SEPARATOR) >= 0;
    }
}
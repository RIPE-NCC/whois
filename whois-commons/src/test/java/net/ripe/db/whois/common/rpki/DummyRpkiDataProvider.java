package net.ripe.db.whois.common.rpki;

import net.ripe.db.whois.common.profiles.WhoisProfile;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

@Component
@Profile({WhoisProfile.TEST})
public class DummyRpkiDataProvider implements RpkiDataProvider {

    private List<Roa> loadedRoas = loadFromResource();

    @Override
    public List<Roa> loadRoas() {
        return loadedRoas;
    }

    public void loadRoas(final List<Roa> roas) {
        this.loadedRoas = roas;
    }

    private static List<Roa> loadFromResource() {
        try {
            return JsonMapper.shared()
                    .readValue(DummyRpkiDataProvider.class.getResourceAsStream("/rpki/roas.json"), Roas.class)
                    .getRoas();
        } catch (JacksonException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
package net.ripe.db.nrtm4.util;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.MapperFeature;
import net.ripe.db.nrtm4.domain.NrtmFileRecord;
import net.ripe.db.nrtm4.domain.NrtmVersionInfo;
import org.apache.commons.lang3.StringUtils;
import tools.jackson.databind.cfg.ConstructorDetector;
import tools.jackson.databind.json.JsonMapper;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;

import static net.ripe.db.nrtm4.util.ByteArrayUtil.byteArrayToHexString;


public class NrtmFileUtil {

    public static final JsonMapper NRTM_MAPPER = JsonMapper.builder()
            .enable(MapperFeature.ALLOW_FINAL_FIELDS_AS_MUTATORS)
            .constructorDetector(ConstructorDetector.USE_DELEGATING)
            .changeDefaultVisibility(vc -> vc.withCreatorVisibility(JsonAutoDetect.Visibility.ANY))
            .build();

    final static SecureRandom SECURE_RANDOM = new SecureRandom();
    public static final String RECORD_SEPARATOR = "\u001E";

    NrtmFileUtil(){
        SECURE_RANDOM.nextBytes(new byte[20]);
    }

    public static String newFileName(final NrtmVersionInfo file) {
        final String prefix = file.type().getFileNamePrefix();
        return String.format("%s.%d.%s.%s.%s.json", prefix, file.version(), file.source().getName(), file.sessionID(), randomHexString());
    }

    public static String newGzFileName(final NrtmVersionInfo file) {
        final String fileName = newFileName(file);
        return String.format("%s.gz", fileName);
    }

    public static String getSource(final String filename) {
        final String[] splitFilename = StringUtils.split(filename, ".");
        return splitFilename.length < 3 ? "" :  splitFilename[2];
    }

    public static String calculateSha256(final byte[] bytes) {
        try {
            final MessageDigest digest = MessageDigest.getInstance("SHA-256");
            final byte[] encodedSha256hex = digest.digest(bytes);
            return byteArrayToHexString(encodedSha256hex);
        } catch (final NoSuchAlgorithmException e) {
            throw new RuntimeException(e);
        }
    }

    private static String randomHexString() {
        return Long.toHexString(SECURE_RANDOM.nextLong()) + Long.toHexString(SECURE_RANDOM.nextLong());
    }

    public static String convertToJSONTextSeq(final NrtmFileRecord record) throws JacksonException {
        return convertToJSONTextSeq(new StringBuilder(), record).toString();
    }

    public static StringBuilder convertToJSONTextSeq(final StringBuilder sb, final NrtmFileRecord record) {
        //TODO[MA]: Should be using a library right now only jq tool supports json-text-sequence
        return sb.append(RECORD_SEPARATOR)
                .append(NRTM_MAPPER.writeValueAsString(record))
                .append("\n");
    }
}

package net.ripe.db.whois.common.dao;

import net.ripe.db.whois.common.rpsl.ObjectType;
import net.ripe.db.whois.common.rpsl.RpslObject;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.util.Set;

public interface VersionDao {
    RpslObject getRpslObject(VersionInfo info);

    @Nullable
    VersionLookupResult findByKey(ObjectType type, String searchKey);

    Set<ObjectType> getObjectType(String searchKey);

    java.util.@NonNull List<VersionInfo> getVersionsForTimestamp(ObjectType type, String searchKey, VersionDateTime timestamp);
}

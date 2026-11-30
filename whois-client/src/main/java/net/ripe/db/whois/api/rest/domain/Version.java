package net.ripe.db.whois.api.rest.domain;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlAttribute;
import jakarta.xml.bind.annotation.XmlRootElement;
import jakarta.xml.bind.annotation.XmlType;

import net.ripe.db.whois.common.concurrent.Immutable;

import static com.fasterxml.jackson.annotation.JsonInclude.Include.NON_EMPTY;

@XmlAccessorType(XmlAccessType.FIELD)
@XmlRootElement(name = "version")
@JsonInclude(NON_EMPTY)
@XmlType(propOrder = {
        "version",
        "timestamp",
        "commitId",
})
@Immutable
public class Version {

    @XmlAttribute
    @JsonProperty
    private String version;
    @XmlAttribute
    @JsonProperty
    private String timestamp;
    @XmlAttribute(name = "commit-id")
    @JsonProperty(value = "commit-id")
    private String commitId;

    public Version(final String version, final String timestamp, final String commitId) {
        this.version = version;
        this.timestamp = timestamp;
        this.commitId = commitId;
    }

    public Version() {
        // required no-arg constructor
    }

    public String getVersion() {
        return version;
    }

    public String getTimestamp() {
        return timestamp;
    }

    public String getCommitId() {
        return commitId;
    }
}

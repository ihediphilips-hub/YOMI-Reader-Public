package com.kage.reader.sources;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/** Static metadata of a source. */
public final class SourceInfo {
    public final String id;
    public final String name;
    public final String baseUrl;
    public final String language;
    public final String contentType;
    /** File name under assets/logos/, only if a real logo was supplied. May be null. */
    public final String logoAsset;
    public final String attribution;
    public final Set<Capability> capabilities;
    public final ChapterOrder chapterOrder;
    public final int connectorVersion;
    public final boolean unsupported;
    public final String note;
    /** Generic connector engine to use (e.g. "madara"), or empty. */
    public final String engine;
    /** True only once the connector was confirmed against this site's real pages. */
    public final boolean verified;
    /** True only after the complete source workflow has been verified on a real Android device. */
    public final boolean deviceVerified;
    public final String researchStatus;
    public final String researchNote;

    private SourceInfo(Builder b) {
        this.id = b.id;
        this.name = b.name;
        this.baseUrl = b.baseUrl;
        this.language = b.language;
        this.contentType = b.contentType;
        this.logoAsset = b.logoAsset;
        this.attribution = b.attribution;
        this.capabilities = Collections.unmodifiableSet(EnumSet.copyOf(b.capabilities));
        this.chapterOrder = b.chapterOrder;
        this.connectorVersion = b.connectorVersion;
        this.unsupported = b.unsupported;
        this.note = b.note;
        this.engine = b.engine;
        this.verified = b.verified;
        this.deviceVerified = b.deviceVerified;
        this.researchStatus = b.researchStatus;
        this.researchNote = b.researchNote;
    }

    public boolean supports(Capability c) {
        return capabilities.contains(c);
    }

    public static final class Builder {
        private final String id;
        private final String name;
        private String baseUrl = "";
        private String language = "";
        private String contentType = "";
        private String logoAsset;
        private String attribution = "";
        private final Set<Capability> capabilities = EnumSet.noneOf(Capability.class);
        private ChapterOrder chapterOrder = ChapterOrder.NEWEST_FIRST;
        private int connectorVersion;
        private boolean unsupported;
        private String note = "";
        private String engine = "";
        private boolean verified;
        private boolean deviceVerified;
        private String researchStatus = "NOT_YET_RESEARCHED";
        private String researchNote = "";

        public Builder(String id, String name) {
            this.id = id;
            this.name = name;
        }

        public Builder baseUrl(String v) { baseUrl = v == null ? "" : v; return this; }
        public Builder language(String v) { language = v == null ? "" : v; return this; }
        public Builder contentType(String v) { contentType = v == null ? "" : v; return this; }
        public Builder logoAsset(String v) { logoAsset = (v == null || v.isEmpty()) ? null : v; return this; }
        public Builder attribution(String v) { attribution = v == null ? "" : v; return this; }
        public Builder capability(Capability c) { capabilities.add(c); return this; }
        public Builder chapterOrder(ChapterOrder o) { chapterOrder = o; return this; }
        public Builder connectorVersion(int v) { connectorVersion = v; return this; }
        public Builder unsupported(boolean v) { unsupported = v; return this; }
        public Builder note(String v) { note = v == null ? "" : v; return this; }
        public Builder engine(String v) { engine = v == null ? "" : v; return this; }
        public Builder verified(boolean v) { verified = v; return this; }
        public Builder deviceVerified(boolean v) { deviceVerified = v; return this; }

        public Builder researchStatus(String v) { researchStatus = v == null ? "NOT_YET_RESEARCHED" : v; return this; }
        public Builder researchNote(String v) { researchNote = v == null ? "" : v; return this; }

        public SourceInfo build() {
            return new SourceInfo(this);
        }
    }
}

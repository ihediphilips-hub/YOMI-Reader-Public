package com.kage.reader.database;

public final class SourceRow {
    public String id;
    public String name;
    public String baseUrl;
    public String language;
    public String capabilities;
    public int connectorVersion;

    public SourceRow(String id, String name, String baseUrl, String language,
                     String capabilities, int connectorVersion) {
        this.id = id;
        this.name = name;
        this.baseUrl = baseUrl;
        this.language = language;
        this.capabilities = capabilities;
        this.connectorVersion = connectorVersion;
    }
}

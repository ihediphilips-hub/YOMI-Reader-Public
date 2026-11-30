package com.kage.reader.sources.repo;

/** A repository could not be used. {@link #kind} lets the UI explain why. */
public final class RepositoryException extends Exception {
    public enum Kind { BAD_ADDRESS, UNREACHABLE, INVALID_JSON, NOT_YOMI_FORMAT, INCOMPATIBLE_LNREADER, UNSUPPORTED_VERSION, TOO_LARGE, EMPTY }

    public final Kind kind;

    public RepositoryException(Kind kind, String message) {
        super(message);
        this.kind = kind;
    }

    public RepositoryException(Kind kind, String message, Throwable cause) {
        super(message, cause);
        this.kind = kind;
    }
}

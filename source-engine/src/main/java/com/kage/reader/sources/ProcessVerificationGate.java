package com.kage.reader.sources;

import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Successful manual verification is remembered only by this process-local instance. */
public final class ProcessVerificationGate {
    private final Set<String> verified = Collections.newSetFromMap(new ConcurrentHashMap<String, Boolean>());

    public boolean isVerified(String sourceId) {
        return sourceId != null && verified.contains(sourceId);
    }

    public void markVerified(String sourceId) {
        if (sourceId != null && !sourceId.trim().isEmpty()) verified.add(sourceId);
    }
}

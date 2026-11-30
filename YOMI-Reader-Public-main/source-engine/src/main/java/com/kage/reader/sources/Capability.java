package com.kage.reader.sources;

/** Operations a source connector can implement. The UI hides what a source lacks. */
public enum Capability {
    SEARCH, POPULAR, LATEST, DETAILS, CHAPTERS, PAGES, UPDATES, FILTERS
}

package com.kage.reader.ui;

import com.kage.reader.sources.MangaEntry;

/** Callback for tapping a manga card (own interface: java.util.function needs API 24). */
public interface MangaClick {
    void onClick(MangaEntry entry);
}

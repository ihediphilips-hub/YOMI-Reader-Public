package com.kage.reader.sources;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** One page of a paginated listing. */
public final class PageResult<T> {
    public final List<T> items;
    public final boolean hasNext;

    public PageResult(List<T> items, boolean hasNext) {
        List<T> safe = new ArrayList<>();
        if (items != null) for (T item : items) if (item != null) safe.add(item);
        this.items = Collections.unmodifiableList(safe);
        this.hasNext = hasNext;
    }
}

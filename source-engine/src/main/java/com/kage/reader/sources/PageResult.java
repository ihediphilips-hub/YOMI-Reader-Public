package com.kage.reader.sources;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** One page of a paginated listing. */
public final class PageResult<T> {
    public final List<T> items;
    public final boolean hasNext;

    public PageResult(List<T> items, boolean hasNext) {
        this.items = Collections.unmodifiableList(new ArrayList<>(items));
        this.hasNext = hasNext;
    }
}

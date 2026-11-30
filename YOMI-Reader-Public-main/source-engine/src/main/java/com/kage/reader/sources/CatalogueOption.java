package com.kage.reader.sources;
/** An actual site-provided navigation link; never a manufactured genre/filter. */
public final class CatalogueOption {
    public enum Kind { SORT, GENRE }
    public final String title, url;
    public final Kind kind;
    public CatalogueOption(String title,String url,Kind kind){this.title=title;this.url=url;this.kind=kind;}
}

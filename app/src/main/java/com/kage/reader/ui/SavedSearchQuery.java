package com.kage.reader.ui;

/** Shared, locale-stable filtering for dedicated Bookmarks and Local search pages. */
public final class SavedSearchQuery {
    private SavedSearchQuery(){}
    public static boolean matches(String title,String chapter,int oneBasedPage,String query){String q=query==null?"":query.trim().toLowerCase(java.util.Locale.ROOT);String text=(title==null?"":title)+" "+(chapter==null?"":chapter)+(oneBasedPage>0?" page "+oneBasedPage:"");return text.toLowerCase(java.util.Locale.ROOT).contains(q);}
}

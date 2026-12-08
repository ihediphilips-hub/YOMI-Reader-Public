package com.kage.reader.core;
import com.kage.reader.sources.*;
import java.util.*;
/** Keep opaque legacy identifiers usable rather than guessing a destructive migration. */
final class LegacyRoutingSource implements MangaSource {
 final MangaSource extension;private final MangaSource original;
 LegacyRoutingSource(MangaSource extension,MangaSource original){this.extension=extension;this.original=original;}
 private MangaSource route(String id){return id!=null&&(id.startsWith("/")||id.startsWith("https://")||id.startsWith("http://"))?extension:original;}
 public SourceInfo getInfo(){return extension.getInfo();}
 public PageResult<MangaEntry> getPopular(int page,CancellationToken t)throws SourceException{return extension.getPopular(page,t);}
 public PageResult<MangaEntry> getLatest(int page,CancellationToken t)throws SourceException{return extension.getLatest(page,t);}
 public PageResult<MangaEntry> search(String q,int page,CancellationToken t)throws SourceException{return extension.search(q,page,t);}
 public MangaDetails getDetails(String id,CancellationToken t)throws SourceException{return route(id).getDetails(id,t);}
 public List<ChapterEntry> getChapters(String id,CancellationToken t)throws SourceException{return route(id).getChapters(id,t);}
 public List<String> getPages(String manga,String chapter,CancellationToken t)throws SourceException{return route(manga).getPages(manga,chapter,t);}
 public Map<String,String> getImageHeaders(){return extension.getImageHeaders();}
}

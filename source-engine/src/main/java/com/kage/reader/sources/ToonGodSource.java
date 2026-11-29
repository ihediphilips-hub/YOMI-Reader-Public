package com.kage.reader.sources;
/** Source-specific archive routing; no cleared live fixture yet. See research report. */
public final class ToonGodSource extends ProfiledMadaraSource {
    public ToonGodSource(SourceInfo i,HttpClient h,ConnectorProfile p){super(i,h,p);}
    // ToonGod uses webtoon/ and webtoon-genre/, not the homepage or default manga/.
    // Chapter AJAX remains enabled only where an actual page exposes its holder.
}

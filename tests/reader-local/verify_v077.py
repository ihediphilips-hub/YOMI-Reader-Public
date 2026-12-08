from pathlib import Path
import json
root=Path(__file__).resolve().parents[2];j=root/'app/src/main/java/com/kage/reader'
rd=(j/'ReaderActivity.java').read_text();geo=(j/'core/ReaderGeometry.java').read_text();br=(j/'ui/BrowseScreen.java').read_text();mg=(root/'source-engine/src/main/java/com/kage/reader/sources/MgekoSource.java').read_text();dt=(root/'source-engine/src/main/java/com/kage/reader/sources/ChapterReleaseDate.java').read_text();de=(j/'ui/DetailsScreen.java').read_text()
checks={
'slider_uses_chapter_local_max':'pageSeek.setMax(com.kage.reader.core.ReaderGeometry.sliderMax(segmentChapters,currentPage,pages.size()))' in rd,
'slider_uses_chapter_local_progress':'pageSeek.setProgress(com.kage.reader.core.ReaderGeometry.sliderProgress(segmentChapters,currentPage,pages.size()))' in rd,
'slider_seek_target_is_chapter_relative':'sliderTarget(seekChapterStart,seek.getProgress(),seekChapterCount)' in rd,
'slider_drag_counter_is_chapter_relative':'seekChapterCount' in rd and 'counter.setText((position + 1) + " / " + count)' in rd,
'slider_geometry_tested':'sliderMax(' in geo and 'sliderTarget(' in geo,
'browse_dropdown_is_anchored':'PopupWindow' in br and 'location[1] + anchor.getHeight()' in br,
'browse_dropdown_is_themed':'Ui.backgroundPopup(activity, 10)' in br and 'Ui.interactive(activity, 0x00000000, 0)' in br,
'browse_dropdown_has_all_actions':all(x in br for x in ['Migrate','Repositories','Browse Settings','Refresh plugins','Bookmarks','Downloads','Random']),
'browse_no_centered_menu':'DownloadStyle.show(popup,menu)' not in br,
'mgeko_reads_release_time':'time.chapter-update' in mg and 'date(published)' in mg,
'unknown_date_is_not_invented':'return 0' in dt and 'Instant.now' not in dt and 'LocalDate.now' not in dt,
'dotted_month_parsed':'replace(".","")' in dt and 'MMM d, uuuu' in dt,
'chapter_list_shows_release_date':'Date unavailable' in de and 'sub.append(date.isEmpty()' in de,
}
assert all(checks.values()),{k:v for k,v in checks.items() if not v}
print('PASS:',len(checks),'0.7.7 structural checks (not device rendering)')
(root/'tests/reader-local/structural-verification-0.7.7.json').write_text(json.dumps(checks,indent=2)+'\n')

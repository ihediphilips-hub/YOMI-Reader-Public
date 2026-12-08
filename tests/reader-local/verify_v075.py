from pathlib import Path
import re,json
root=Path(__file__).resolve().parents[2];j=root/'app/src/main/java/com/kage/reader'
style=(j/'ui/DownloadStyle.java').read_text();local=(j/'ui/LocalScreen.java').read_text();book=(j/'ui/BookmarksScreen.java').read_text();browse=(j/'ui/BrowseScreen.java').read_text();draw=(j/'ui/CircularSelectionDrawable.java').read_text();search=(j/'ui/SavedSearchScreen.java').read_text()
checks={
 'chapter_selectors_are_circles':'drawCircle(cx,cy,8.5f*unit' in draw and 'CircularSelectionDrawable.apply(check)' in (j/'ui/DownloadDialog.java').read_text(),
 'circle_keeps_checkbox_semantics':'extends Drawable' in draw and 'android.R.attr.state_checked' in draw,
 'local_has_no_explanatory_sentence':'Save something from an online catalog' not in local,
 'local_has_no_duplicate_action':'Add folder or file' not in local,
 'local_search_opens_page':'activity.push(new LocalSearchScreen(activity))' in local,
 'bookmarks_search_opens_page':'activity.push(new BookmarksSearchScreen(activity))' in book,
 'no_inline_search_fields':all('new android.widget.EditText' not in p.read_text() for p in [j/'ui/LocalScreen.java',j/'ui/BookmarksScreen.java']),
 'search_page_is_search_first':'input.requestFocus()' in search and 'SHOW_IMPLICIT' in search,
 'search_pages_filter_titles':'SavedSearchQuery.matches' in search and 'SavedSearchQuery.matches' in (j/'ui/BookmarksSearchScreen.java').read_text(),
 'bookmark_page_targets_saved_page':'activity.openReader(entry,b.chapterId,b.pageIndex)' in (j/'ui/BookmarksSearchScreen.java').read_text(),
 'local_page_targets_offline_reader':'LocalReading.open(activity,entry)' in (j/'ui/LocalSearchScreen.java').read_text(),
 'browse_uses_themed_popup':'DownloadStyle.show(popup,menu)' in browse and 'PopupMenu' not in browse,
 'browse_popup_has_all_actions':all(label in browse for label in ['Migrate','Repositories','Browse Settings','Refresh plugins','Bookmarks','Downloads','Random']),
 'browse_dot_still_opens_menu':'showMenu(more)' in browse,
 'no_toasts':not any('Toast.makeText' in p.read_text() for p in j.rglob('*.java')),
}
assert all(checks.values()),checks
print('PASS:',len(checks),'0.7.5 requested-UI structural checks (not device rendering)')
(root/'tests/reader-local/structural-verification-0.7.5.json').write_text(json.dumps(checks,indent=2)+'\n')

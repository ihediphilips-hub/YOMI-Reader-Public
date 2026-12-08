from pathlib import Path
import re,json
root=Path(__file__).resolve().parents[2];j=root/'app/src/main/java/com/kage/reader'
ui=(j/'ui/Ui.java').read_text();dialog=(j/'ui/DownloadDialog.java').read_text();style=(j/'ui/DownloadStyle.java').read_text();main=(j/'MainActivity.java').read_text();reader=(j/'ReaderActivity.java').read_text()
checks={
'no_system_toast_calls':not any('Toast.makeText' in p.read_text() for p in j.rglob('*.java')),
'no_range_dialog': 'Select range' not in dialog and 'void range(' not in dialog,
'drag_selection_wired':'new ChapterSelectionList(a,selected)' in dialog,
'centered_download_popups':'Ui.showPopup(dialog,sheet)' in style and 'w.setGravity(Gravity.CENTER)' in ui,
'separate_sheet_route':'showExpandable' in style and 'Ui.showBottomSheet(dialog,sheet)' in style,
'neutral_buttons':'primary ? BUTTON : PANEL_HI' in ui and 'round(c, primary ? BUTTON : PANEL_HI, 10)' in ui,
'neutral_surface_palette':'PILL = BUTTON; PILL_TEXT = ACCENT;' in ui,
'no_boundary_pills':'No newer chapter' not in reader and 'No earlier chapter' not in reader,
'no_chapter_message_setting':'Chapter change message' not in (j/'ui/ReaderSettingsView.java').read_text(),
'sequential_startup_fade':'rootView.setAlpha(0f)' in main and 'rootView.animate().alpha(1f)' in main,
'neutral_controls':'mix(CONTROL & 0x00FFFFFF, CONTROL, p)' in ui,
'queue_errors_inline':'operationError.setText(state.operationError)' in (j/'ui/DownloadsScreen.java').read_text(),
'oldest_first_marker_preserved':'oldestFirst' in (j/'core/DownloadManager.java').read_text(),
}
assert all(checks.values()),checks
print('PASS:',len(checks),'0.7.3 structural checks (not device tests)')
(root/'tests/reader-local/structural-verification-0.7.3.json').write_text(json.dumps(checks,indent=2)+'\n')

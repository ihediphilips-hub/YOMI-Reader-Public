# 0.7.21 — Source replacement, action feedback and settings search

## Source updates
- Available plugins that provide an existing built-in website and language show **Update**, both in Browse → Plugins and on Plugin details. New websites still show Install.
- Installation reuses the existing source ID when possible, retaining library, history, progress and pins. The plugin becomes the active provider. Uninstalling it restores the original built-in connector.
- Settings → Sources catalog now uses the same installed-provider selection as Browse → Sources instead of listing the raw registry. This fixes the screenshot's duplicate “Vortex Scans” / “VortexScans” rows, including plugins already installed with a different source ID. Older source records are retained, not deleted or destructively migrated.
- Explicit historical Vortex domain aliases are recognised; different languages, paths, ports and unrelated websites remain separate. No fuzzy display-name merge.

## App styling and feedback
- Replaced the native “Checking repository…” progress dialog with a rounded, app-coloured popup and accented spinner, with lifecycle-safe dismissal.
- Shared app dialogs now colour their text, choice controls and indicators with the current app palette.
- Short in-app confirmation pills replace the old success-message suppression: installed, updated, uninstalled, favourited, unfavourited, copied, source pinned/unpinned, repository added/removed, bookmark deleted, history deleted, queue saved, downloads paused/resumed/cancelled/deleted, incognito changed.
- Download queue and deletion messages occur after storage work completes, not just after a button press. Real failures remain readable dialogs.
- No confirmation pills on the reader page. Bookmark creation takes place in the reader and therefore deliberately stays silent there.

## Settings search
- Opening an option scrolls its full clickable row into view and highlights it for 3 seconds, with an accessibility announcement. Searching Theme opens Appearance, reveals the Theme row and highlights it rather than merely opening the page.

Connection retries from the working 0.7.20 build are unchanged. Database schema, reader rendering and source replacement routing are preserved.

Android 8+; version 0.7.21 / code 41. Standard and Preview use the same certificate as their delivered 0.7.20 variants. Back up first, then install over the matching variant; do not uninstall or clear data.

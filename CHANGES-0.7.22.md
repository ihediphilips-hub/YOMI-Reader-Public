# 0.7.22 — Plugins scrolling and background source updates

- Plugins list rows now recycle their views using separate view types. Language/version text is prepared once while building the list, not on every row draw. The row binder no longer searches the entire source registry to decide whether to draw Update.
- Rows always display the download icon, including outdated installed plugins. Tapping it opens Plugin details, where Update is retained. Existing source/details routing is unchanged.
- Logo disk reads and bundled-asset decoding run off the UI thread. Visible Plugins rows reuse memory-cached icons; new logo work is deferred during dragging/flinging. Logo workers are bounded. Letter placeholders remain until the icon is ready.
- In-app confirmation pills use a white surface and dark text in light theme. Dark theme retains its previous styling. No reader-page confirmation pills.
- Added a default-off **Source auto update** switch inside the existing **Network preferences** section, also discoverable through settings search. It checks enabled repositories and updates already installed source plugins in a single low-priority background lane. Enabling starts a check when internet is validated; periodic checks are every six hours (Android may defer them). Checks/installations wait while the Plugins list is scrolling. Turning off prevents further installations; it does not interrupt an installation already being committed.
- Auto-updates never install a new plugin. APK updates require the installed provider's signing key, package and source ID, plus a newer version code; the APK is verified by the existing installer before the working provider is changed. Declarative plugins remain on their approved repository. Failed updates keep the previous provider. The install lock rechecks consent and installation state to prevent a concurrent manual uninstall from being undone.
- Built-in sources are shipped inside Yomi: their code updates with the app, not this switch. Replacing a built-in with a new downloaded plugin still requires manual approval.

Library, history, progress, database schema, source replacement and 0.7.20 reader connection retries are unchanged.

Android 8+; 0.7.22 / version code 42. Standard and Preview use the same signing certificate as 0.7.21. Back up first and install over the matching variant. Never uninstall or clear data.

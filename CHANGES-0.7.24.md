# 0.7.24 — Correct automatic source replacement

This supersedes 0.7.23's restriction that built-in sources could only update with Yomi. The user's intended workflow is the same as Plugins → download icon → Update, but automatically.

- Source auto update now queues matching built-in-source replacements from the enabled trusted Keiyoushi repository even when no plugin is installed yet. It also keeps already installed plugins updated.
- Matches use website and language, including the existing verified historical domain aliases. No fuzzy name matching. Unrelated repository plugins do not install. Initial executable replacements require the built-in Keiyoushi signing key; other repositories' brand-new plugins still require manual installation. Already installed plugins from enabled custom repositories retain same-signer update support.
- The queue uses one replacement per website/language and runs sequentially. Existing phone checking/progress/results notifications and unified Notifications settings remain.
- Installation reuses the manual Update route with canonical source ID preservation, old-provider compatibility routing and rollback. Library/history/progress and other source records are not deleted or migrated.
- Enabling now asks once for explicit permission to replace built-in sources with executable plugins. An old 0.7.23 auto-update setting does not silently authorize this expanded behaviour: enable it again and accept the confirmation. It remains enabled across relaunches afterwards.
- Manual plugin uninstall excludes that plugin from auto replacement; it is not immediately reinstalled. A later successful manual install removes that exclusion.
- Enabled repository, preference/consent, site/language identity, occupation by another installed provider, signature and exclusion are rechecked under the install lock. Failures retain the working source.
- Queue planning indexes native site identities once; it does not add registry scans to scrolling row binds. Full-box plugin logos, accent-tinted actions and no-reader-toast behaviour from 0.7.23 are unchanged.

Native connectors and external APK plugins have independent version schemes. Automatic first replacement therefore follows the existing manual Update definition (matching built-in website/language), not an invented comparison of unrelated version numbers. Subsequent installed-plugin updates require a newer plugin version.

0.7.24 / version code 44; Android 8+. Same signer as 0.7.23. Back up first; install Standard over Standard or Preview over Preview. Never uninstall or clear data.

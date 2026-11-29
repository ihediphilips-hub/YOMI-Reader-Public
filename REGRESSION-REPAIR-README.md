# Yomi 0.6.3 regression repair

Start with `docs/regression-0.6.3/02-results.md`: confirmed defects, smallest fixes, exact local test/build outcomes, limitations, and Termux push instructions.

Local validation and APK build PASS. Hosted GitHub acceptance PENDING; this archive does not claim a pushed commit or hosted artifact.

The rebuilt debug APK is `artifacts/YOMI-v0.6.3-regression-debug.apk`. Version remains 0.6.3/code 17. Device execution was not performed.

All 2,090 original handoff files remain; 6 files changed, 1 test added, 483 fixture resources and 1,344 parser/processor source files remain byte-identical. Historical reports are retained as provenance, not current test evidence. Current evidence is under `docs/regression-0.6.3`.

Use the provided hash-checked apply-to-checkout.py helper against a fresh GitHub main checkout; do not bulk-overwrite an unseen newer repo or force-push.

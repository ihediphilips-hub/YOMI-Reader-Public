# Reader / Local regression tests

Run `python3 tests/reader-local/verify_ordered_reader.py` with JDK 17 available (or JAVA_HOME set). The harness extracts the actual ReaderPages implementation from ImageLoader.java and checks its ordering, retry, recycled-view and cancellation behaviour against minimal JVM UI/cache doubles. Generated classes are written only under app/build.

The LocalReaderDeviceTest instrumentation class requires Android. Its source is included and its test APK was compiled, but the tests were not executed on a device during delivery. See READER-LOCAL-VERIFICATION.md for the verification boundary.

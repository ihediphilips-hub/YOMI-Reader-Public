package com.kage.reader.sources.repo;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;

/**
 * Persists the user's repository list, the installed plugin definitions and a cached copy of each
 * repository index (so the Plugins tab still lists entries offline). Plain files in one directory.
 */
public final class RepositoryStore {
    public static final class Repo {
        public String url;
        public String name = "";
        public boolean enabled = true;
    }

    private final File dir;
    private final File reposFile;
    private final File pluginsDir;
    private final File cacheDir;
    private final Gson gson = new Gson();

    public RepositoryStore(File dir) {
        this.dir = dir;
        this.reposFile = new File(dir, "repositories.json");
        this.pluginsDir = new File(dir, "installed");
        this.cacheDir = new File(dir, "index-cache");
    }

    // ------------------------------------------------------------ repositories

    public synchronized List<Repo> repos() {
        try {
            if (!reposFile.isFile()) return new ArrayList<>();
            String json = new String(Files.readAllBytes(reposFile.toPath()), StandardCharsets.UTF_8);
            List<Repo> list = gson.fromJson(json, new TypeToken<List<Repo>>() {}.getType());
            List<Repo> out = new ArrayList<>();
            if (list != null) for (Repo r : list) if (r != null && r.url != null) out.add(r);
            return out;
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    /** Adds a repository. Returns false if the same address is already in the list. */
    public synchronized boolean addRepo(String url, String name) throws IOException {
        List<Repo> list = repos();
        for (Repo r : list) if (r.url.equalsIgnoreCase(url)) return false;
        Repo r = new Repo();
        r.url = url;
        r.name = name == null ? "" : name;
        list.add(r);
        writeRepos(list);
        return true;
    }

    public synchronized void setEnabled(String url, boolean enabled) throws IOException {
        List<Repo> list = repos();
        for (Repo r : list) if (r.url.equalsIgnoreCase(url)) r.enabled = enabled;
        writeRepos(list);
    }

    public synchronized void setName(String url, String name) throws IOException {
        List<Repo> list = repos();
        for (Repo r : list) if (r.url.equalsIgnoreCase(url)) r.name = name;
        writeRepos(list);
    }

    /** Removes the repository and its cached index. Installed plugins are deliberately kept. */
    public synchronized void removeRepo(String url) throws IOException {
        List<Repo> list = repos();
        List<Repo> kept = new ArrayList<>();
        for (Repo r : list) if (!r.url.equalsIgnoreCase(url)) kept.add(r);
        writeRepos(kept);
        File cached = cacheFile(url);
        if (cached.isFile() && !cached.delete()) cached.deleteOnExit();
    }

    private void writeRepos(List<Repo> list) throws IOException {
        atomicWrite(reposFile, gson.toJson(list));
    }

    // --------------------------------------------------------------- index cache

    public synchronized void cacheIndex(String url, String json) throws IOException {
        atomicWrite(cacheFile(url), json);
    }

    /** Cached raw index JSON or null. */
    public synchronized String cachedIndex(String url) {
        try {
            File f = cacheFile(url);
            return f.isFile() ? new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8) : null;
        } catch (IOException e) {
            return null;
        }
    }

    private File cacheFile(String url) {
        return new File(cacheDir, sha1(url.toLowerCase()) + ".json");
    }

    // -------------------------------------------------------- installed plugins

    public synchronized void saveInstalled(PluginEntry e) throws IOException {
        atomicWrite(new File(pluginsDir, e.id + ".json"), gson.toJson(e));
    }

    public synchronized boolean deleteInstalled(String id) {
        File f = new File(pluginsDir, id + ".json");
        return !f.exists() || f.delete();
    }

    /** Installed definitions that still pass validation; damaged files are skipped. */
    public synchronized List<PluginEntry> installed() {
        List<PluginEntry> out = new ArrayList<>();
        File[] files = pluginsDir.listFiles();
        if (files == null) return out;
        for (File f : files) {
            if (!f.getName().endsWith(".json")) continue;
            try {
                PluginEntry e = gson.fromJson(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8), PluginEntry.class);
                if (e != null && RepositoryIndex.validate(e) == null) out.add(e);
            } catch (Exception ignored) {
                // a damaged definition is ignored rather than crashing start-up
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ helpers

    private static void atomicWrite(File target, String content) throws IOException {
        File parent = target.getParentFile();
        if (parent != null && !parent.isDirectory() && !parent.mkdirs()) throw new IOException("Cannot create " + parent);
        File tmp = new File(parent, target.getName() + ".tmp");
        Files.write(tmp.toPath(), content.getBytes(StandardCharsets.UTF_8));
        Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
    }

    private static String sha1(String s) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-1").digest(s.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}

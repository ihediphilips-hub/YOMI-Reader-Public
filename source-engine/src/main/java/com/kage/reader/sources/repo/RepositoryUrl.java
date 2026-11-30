package com.kage.reader.sources.repo;

import java.net.URI;
import java.util.Locale;

/**
 * Turns what the user typed into the HTTPS address of a repository index.
 * Accepted: a direct https link to a .json index, "owner/repo", or a github.com repository link.
 * GitHub shorthands resolve to raw.githubusercontent.com/owner/repo/BRANCH/index.json (branch main by default).
 */
public final class RepositoryUrl {
    private RepositoryUrl() {}

    public static String normalize(String input) throws RepositoryException {
        String s = input == null ? "" : input.trim();
        if (s.isEmpty()) throw bad("Enter a repository address.");
        if (s.matches("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+")) {
            return github(s, "main");
        }
        if (!s.contains("://")) {
            if (s.toLowerCase(Locale.ROOT).startsWith("github.com/")) s = "https://" + s;
            else throw bad("Use an https link to a .json index, or owner/repo for a GitHub repository.");
        }
        URI u;
        try {
            u = new URI(s);
        } catch (Exception e) {
            throw bad("That is not a valid web address.");
        }
        if (!"https".equalsIgnoreCase(u.getScheme())) throw bad("Only secure https:// addresses are allowed.");
        if (u.getHost() == null || u.getUserInfo() != null) throw bad("That is not a valid web address.");
        String host = u.getHost().toLowerCase(Locale.ROOT);
        String path = u.getPath() == null ? "" : u.getPath();
        if (host.equals("github.com") || host.equals("www.github.com")) {
            String[] parts = path.replaceAll("^/+", "").split("/");
            if (parts.length >= 2 && !parts[0].isEmpty() && !parts[1].isEmpty()) {
                String repo = parts[1].replaceAll("\\.git$", "");
                String branch = "main";
                if (parts.length >= 4 && parts[2].equals("tree")) branch = parts[3];
                return github(parts[0] + "/" + repo, branch);
            }
            throw bad("Use a link like https://github.com/owner/repo.");
        }
        if (!path.toLowerCase(Locale.ROOT).endsWith(".json")) {
            throw bad("The address must point to a .json repository index.");
        }
        int port = u.getPort() == 443 ? -1 : u.getPort();
        return "https://" + host + (port == -1 ? "" : ":" + port) + (u.getRawPath() == null ? "" : u.getRawPath())
                + (u.getRawQuery() == null ? "" : "?" + u.getRawQuery());
    }

    private static String github(String ownerRepo, String branch) {
        return "https://raw.githubusercontent.com/" + ownerRepo + "/" + branch + "/index.json";
    }

    private static RepositoryException bad(String m) {
        return new RepositoryException(RepositoryException.Kind.BAD_ADDRESS, m);
    }
}

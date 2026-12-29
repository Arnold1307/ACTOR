package com.actor.integration.vcs;

import java.util.regex.Pattern;

/**
 * Decides which branches ACTOR may push to. Agents propose, a human merges: the default branch is never a target.
 */
public final class PushBranch {

    // The name also becomes part of API URLs, so characters such as ? # % and ".." must not get through.
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]*(/[A-Za-z0-9_][A-Za-z0-9._-]*)*");
    private static final int MAX_LENGTH = 200;

    private PushBranch() {}

    /**
     * Returns the trimmed name, or throws {@link IllegalArgumentException} if ACTOR must not push there.
     * Asks the provider for the real default branch, because the one stored on the connection is typed in by users.
     */
    public static String require(String name, VcsClient client, VcsConnection connection) {
        String branch = name.strip();
        if (branch.length() > MAX_LENGTH || !NAME.matcher(branch).matches() || branch.contains("..")
                || branch.endsWith(".") || branch.endsWith(".lock")
                || branch.startsWith("refs/") || branch.startsWith("heads/")) {
            throw new IllegalArgumentException("Ungültiger Branch-Name. Erlaubt sind Buchstaben ohne Umlaute, Ziffern "
                    + "und . _ - / (zum Beispiel feature/mein-feature).");
        }
        if (branch.equalsIgnoreCase("main") || branch.equalsIgnoreCase("master")
                || branch.equalsIgnoreCase(connection.getDefaultBranch())
                || branch.equalsIgnoreCase(client.getDefaultBranch(connection.getRepoUrl()))) {
            throw new IllegalArgumentException("Auf den Standard-Branch „" + branch
                    + "“ wird nicht direkt gepusht. Bitte einen eigenen Branch angeben.");
        }
        return branch;
    }
}

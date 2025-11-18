package com.company.cicd.cli.util;

import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.api.Status;
import org.eclipse.jgit.api.errors.GitAPIException;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;

import java.io.IOException;
import java.nio.file.Path;

/**
 * Utility class for Git operations.
 * Provides methods to get current branch, commit, and validate Git state.
 * 
 * IMPORTANT: This class only considers committed changes in the Git repository.
 * Any local uncommitted changes are ignored by the CI/CD system to ensure
 * reproducible builds and consistent behavior.
 */
public class GitUtil {

    private static final int SHORT_COMMIT_LENGTH = 7;
    private static final String REFS_HEADS_PREFIX = "refs/heads/";
    private static final int REFS_HEADS_PREFIX_LENGTH = REFS_HEADS_PREFIX.length();

    /**
     * Gets the current branch name of the Git repository.
     *
     * @param workingDirectory the working directory containing the Git repository
     * @return the current branch name, or null if not in a Git repository
     * @throws IOException if there's an error accessing the Git repository
     */
    public static String getCurrentBranch(Path workingDirectory) throws IOException {
        Repository repository = getRepository(workingDirectory);
        if (repository == null) {
            return null;
        }
        try {
            String branch = repository.getBranch();
            if (branch == null) {
                return null;
            }
            // Extract just the branch name (e.g., "main" from "refs/heads/main")
            // Handles both formats: "main" or "refs/heads/main"
            if (branch.startsWith(REFS_HEADS_PREFIX)) {
                return branch.substring(REFS_HEADS_PREFIX_LENGTH);
            }
            return branch;
        } finally {
            repository.close();
        }
    }

    /**
     * Gets the current commit hash of the Git repository.
     * This returns the HEAD commit (last committed state), ignoring any local
     * uncommitted changes.
     *
     * @param workingDirectory the working directory containing the Git repository
     * @return the current commit hash, or null if not in a Git repository
     * @throws IOException if there's an error accessing the Git repository
     */
    public static String getCurrentCommit(Path workingDirectory) throws IOException {
        Repository repository = getRepository(workingDirectory);
        if (repository == null) {
            return null;
        }
        try {
            ObjectId head = repository.resolve("HEAD");
            if (head == null) {
                return null;
            }
            return head.getName();
        } finally {
            repository.close();
        }
    }

    /**
     * Checks if the current Git state matches the specified branch and commit.
     * This compares against the committed state (HEAD), ignoring any local
     * uncommitted changes.
     *
     * @param workingDirectory the working directory containing the Git repository
     * @param expectedBranch   the expected branch name (null to skip branch check)
     * @param expectedCommit   the expected commit hash (null to skip commit check)
     * @return true if the current state matches the expected values, false
     *         otherwise
     * @throws IOException if there's an error accessing the Git repository
     */
    public static boolean isCurrentState(Path workingDirectory, String expectedBranch, String expectedCommit)
            throws IOException {
        Repository repository = getRepository(workingDirectory);
        if (repository == null) {
            return false;
        }
        try {
            // Check branch if specified
            if (expectedBranch != null) {
                String currentBranch = getCurrentBranch(workingDirectory);
                if (currentBranch == null || !expectedBranch.equals(currentBranch)) {
                    return false;
                }
            }

            // Check commit if specified
            if (expectedCommit != null) {
                ObjectId head = repository.resolve("HEAD");
                if (head == null || !expectedCommit.equals(head.getName())) {
                    return false;
                }
            }

            return true;
        } finally {
            repository.close();
        }
    }

    /**
     * Checks if the working directory is a Git repository.
     *
     * @param workingDirectory the working directory to check
     * @return true if it's a Git repository, false otherwise
     */
    public static boolean isGitRepository(Path workingDirectory) {
        try (Repository repository = getRepository(workingDirectory)) {
            return repository != null;
        } catch (IOException e) {
            return false;
        }
    }

    /**
     * Gets the Git repository for the given working directory.
     *
     * @param workingDirectory the working directory containing the Git repository
     * @return the Git repository, or null if not found
     * @throws IOException if there's an error accessing the Git repository
     */
    @edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value = "BC_UNCONFIRMED_CAST_OF_RETURN_VALUE", 
            justification = "FileRepositoryBuilder.build() returns Repository, not BaseRepositoryBuilder. This is a false positive.")
    private static Repository getRepository(Path workingDirectory) throws IOException {
        try {
            // First try to find .git starting from workingDirectory and searching up
            Path gitDir = findGitDirectory(workingDirectory);
            if (gitDir == null) {
                return null;
            }

            // Build repository from the found .git directory
            FileRepositoryBuilder builder = new FileRepositoryBuilder();
            // Note: build() returns Repository, which is the correct type
            // The BC_UNCONFIRMED_CAST warning is a false positive - FileRepositoryBuilder.build() 
            // is designed to return Repository, not BaseRepositoryBuilder
            Repository repository = builder
                    .setGitDir(gitDir.toFile())
                    .build();

            return repository;
        } catch (Exception e) {
            // Return null if repository cannot be opened
            return null;
        }
    }

    /**
     * Finds the .git directory by searching upward from the given path.
     *
     * @param workingDirectory the directory to start searching from
     * @return the path to the .git directory, or null if not found
     */
    private static Path findGitDirectory(Path workingDirectory) {
        Path current = workingDirectory.toAbsolutePath();
        while (current != null && current.getParent() != null) {
            Path gitDir = current.resolve(".git");
            if (java.nio.file.Files.exists(gitDir)) {
                return gitDir;
            }
            current = current.getParent();
        }
        return null;
    }

    /**
     * Gets the short commit hash (first 7 characters) of the current commit.
     *
     * @param workingDirectory the working directory containing the Git repository
     * @return the short commit hash, or null if not in a Git repository
     * @throws IOException if there's an error accessing the Git repository
     */
    public static String getCurrentShortCommit(Path workingDirectory) throws IOException {
        String fullCommit = getCurrentCommit(workingDirectory);
        if (fullCommit == null) {
            return null;
        }
        return fullCommit.substring(0, Math.min(SHORT_COMMIT_LENGTH, fullCommit.length()));
    }

    /**
     * Expands a short commit hash to its full hash.
     * This method resolves short commit hashes (like "ae089e3") to their full SHA-1
     * hash.
     * If the provided hash is already a full hash, it returns it unchanged.
     *
     * @param workingDirectory the working directory containing the Git repository
     * @param commitHash       the commit hash (short or full)
     * @return the full commit hash, or null if the commit cannot be resolved
     * @throws IOException if there's an error accessing the Git repository
     */
    public static String expandCommitHash(Path workingDirectory, String commitHash) throws IOException {
        if (commitHash == null || commitHash.isEmpty()) {
            return null;
        }

        Repository repository = getRepository(workingDirectory);
        if (repository == null) {
            return null;
        }
        try {
            ObjectId objectId = repository.resolve(commitHash);
            if (objectId == null) {
                return null;
            }
            return objectId.getName();
        } finally {
            repository.close();
        }
    }

    /**
     * Checks if there are any uncommitted changes in the working directory.
     * This includes modified, added, deleted, and untracked files.
     *
     * @param workingDirectory the working directory containing the Git repository
     * @return true if there are uncommitted changes, false otherwise
     * @throws IOException if there's an error accessing the Git repository
     */
    public static boolean hasUncommittedChanges(Path workingDirectory) throws IOException {
        Repository repository = getRepository(workingDirectory);
        if (repository == null) {
            return false;
        }
        try {
            try (Git git = new Git(repository)) {
                Status status = git.status().call();

                // Check for all types of uncommitted changes including untracked files
                boolean hasChanges = !status.getModified().isEmpty() ||
                        !status.getAdded().isEmpty() ||
                        !status.getRemoved().isEmpty() ||
                        !status.getChanged().isEmpty() ||
                        !status.getConflicting().isEmpty() ||
                        !status.getUntracked().isEmpty();

                return hasChanges;
            } catch (GitAPIException e) {
                throw new IOException("Failed to check Git status: " + e.getMessage(), e);
            }
        } finally {
            repository.close();
        }
    }

    /**
     * Gets a detailed status of uncommitted changes in the working directory.
     * Returns information about modified, added, deleted, and untracked files.
     *
     * @param workingDirectory the working directory containing the Git repository
     * @return a string describing the uncommitted changes, or null if no changes
     * @throws IOException if there's an error accessing the Git repository
     */
    public static String getUncommittedChangesStatus(Path workingDirectory) throws IOException {
        Repository repository = getRepository(workingDirectory);
        if (repository == null) {
            return null;
        }
        try {
            try (Git git = new Git(repository)) {
                Status status = git.status().call();

                // Check for all types of uncommitted changes including untracked files
                boolean hasChanges = !status.getModified().isEmpty() ||
                        !status.getAdded().isEmpty() ||
                        !status.getRemoved().isEmpty() ||
                        !status.getChanged().isEmpty() ||
                        !status.getConflicting().isEmpty() ||
                        !status.getUntracked().isEmpty();

                if (!hasChanges) {
                    return null;
                }

                StringBuilder sb = new StringBuilder();
                sb.append("Uncommitted changes detected:\n");

                if (!status.getModified().isEmpty()) {
                    sb.append("  Modified files:\n");
                    for (String file : status.getModified()) {
                        sb.append("    ").append(file).append("\n");
                    }
                }

                if (!status.getAdded().isEmpty()) {
                    sb.append("  Added files:\n");
                    for (String file : status.getAdded()) {
                        sb.append("    ").append(file).append("\n");
                    }
                }

                if (!status.getRemoved().isEmpty()) {
                    sb.append("  Deleted files:\n");
                    for (String file : status.getRemoved()) {
                        sb.append("    ").append(file).append("\n");
                    }
                }

                if (!status.getChanged().isEmpty()) {
                    sb.append("  Changed files:\n");
                    for (String file : status.getChanged()) {
                        sb.append("    ").append(file).append("\n");
                    }
                }

                if (!status.getUntracked().isEmpty()) {
                    sb.append("  Untracked files:\n");
                    for (String file : status.getUntracked()) {
                        sb.append("    ").append(file).append("\n");
                    }
                }

                if (!status.getConflicting().isEmpty()) {
                    sb.append("  Conflicting files:\n");
                    for (String file : status.getConflicting()) {
                        sb.append("    ").append(file).append("\n");
                    }
                }

                return sb.toString();
            } catch (GitAPIException e) {
                throw new IOException("Failed to check Git status: " + e.getMessage(), e);
            }
        } finally {
            repository.close();
        }
    }

    /**
     * Gets the repository URL from the Git remote origin.
     *
     * @param workingDirectory the working directory containing the Git repository
     * @return the repository URL, or null if not in a Git repository or no remote
     *         configured
     * @throws IOException if there's an error accessing the Git repository
     */
    public static String getRepositoryUrl(Path workingDirectory) throws IOException {
        Repository repository = getRepository(workingDirectory);
        if (repository == null) {
            return null;
        }
        try {
            org.eclipse.jgit.transport.RemoteConfig remoteConfig;
            try {
                remoteConfig = new org.eclipse.jgit.transport.RemoteConfig(
                        repository.getConfig(),
                        "origin");
            } catch (Exception e) {
                return null;
            }

            if (remoteConfig.getURIs().isEmpty()) {
                return null;
            }

            return remoteConfig.getURIs().get(0).toString();
        } finally {
            repository.close();
        }
    }
}

package com.tacticalmc.content;

/**
 * One file in a remote content folder: the name the mod saves it under, the size
 * GitHub reports and the blob SHA used to decide whether the local copy is stale.
 *
 * @param name file name only, already sanitised by {@link ContentIndex}
 * @param size size in bytes, or {@code -1} when GitHub did not report one
 * @param sha  the git blob SHA-1, forty lowercase hex characters
 */
public record ContentItem(String name, long size, String sha) {
}

package com.tacticalmc.content;

import java.util.List;

/**
 * Where the mod reads content from. The GitHub implementation is
 * {@link GitHubContent}; the interface exists so the sync logic can be tested
 * without a network and so an operator could point the mod at a mirror.
 */
public interface ContentSource {
    /** Files in {@code path} of the configured repository and ref. */
    List<ContentItem> list(String path) throws ContentException;

    /** The bytes of {@code item} from {@code path}, at most the sync limit. */
    byte[] download(String path, ContentItem item) throws ContentException;
}

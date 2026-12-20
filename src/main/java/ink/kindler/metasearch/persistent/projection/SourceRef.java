package ink.kindler.metasearch.persistent.projection;

// A record, not an interface projection: interface proxies cost ~1 KB each, too much for 75k Gutenberg books
public record SourceRef(Long id, String sourceId, String sourceHash) {
}

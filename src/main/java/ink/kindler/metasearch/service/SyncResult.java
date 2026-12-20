package ink.kindler.metasearch.service;

public record SyncResult(int inserted, int updated, int unchanged, int deleted, boolean deletionSkipped) {
}

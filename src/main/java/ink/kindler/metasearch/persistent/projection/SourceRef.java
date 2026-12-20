package ink.kindler.metasearch.persistent.projection;

public interface SourceRef {
  Long getId();

  String getSourceId();

  String getSourceHash();
}

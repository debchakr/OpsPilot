package com.cgi.opspilot.platform.knowledge;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "opspilot.knowledge")
public class KnowledgeProperties {
  private String embeddingUrl = "http://localhost:11434";
  private String embeddingModel = "nomic-embed-text";
  private int dimensions = 768;
  private int chunkSize = 800;
  private int defaultTopK = 4;

  public String getEmbeddingUrl() {
    return embeddingUrl;
  }

  public void setEmbeddingUrl(String embeddingUrl) {
    this.embeddingUrl = embeddingUrl;
  }

  public String getEmbeddingModel() {
    return embeddingModel;
  }

  public void setEmbeddingModel(String embeddingModel) {
    this.embeddingModel = embeddingModel;
  }

  public int getDimensions() {
    return dimensions;
  }

  public void setDimensions(int dimensions) {
    this.dimensions = dimensions;
  }

  public int getChunkSize() {
    return chunkSize;
  }

  public void setChunkSize(int chunkSize) {
    this.chunkSize = chunkSize;
  }

  public int getDefaultTopK() {
    return defaultTopK;
  }

  public void setDefaultTopK(int defaultTopK) {
    this.defaultTopK = defaultTopK;
  }
}

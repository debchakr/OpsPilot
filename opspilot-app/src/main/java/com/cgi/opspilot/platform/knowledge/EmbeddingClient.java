package com.cgi.opspilot.platform.knowledge;

import java.util.List;

public interface EmbeddingClient {
    List<float[]> embed(List<String> texts);
}
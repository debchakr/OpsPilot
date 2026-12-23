package com.cgi.opspilot.platform.analysis;

/** convert prompt into a structured investigation result. A Spring AI chat model - Gemini, a mock in the local profile. */
interface InsightGenerator {

    InvestigationResult generate(String prompt);

    String modelName();
}

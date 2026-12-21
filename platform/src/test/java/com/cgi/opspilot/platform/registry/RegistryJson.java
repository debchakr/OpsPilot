package com.cgi.opspilot.platform.registry;

/** Request bodies for the registry API, kept as plain JSON so the tests exercise the real wire format. */
final class RegistryJson {

    private RegistryJson() {
    }

    /** Body for {@code POST /api/applications}. */
    static String app(String name) {
        return """
                {"name":"%s","description":"Sample","ownerTeam":"team-a","runbookUrl":"https://wiki.example.com/runbook"}"""
                .formatted(name);
    }

    /** Body for {@code POST /api/applications/{id}/environments}, and one entry of a registration. */
    static String env(String name, String baseUrl) {
        return """
                {"name":"%s","baseUrl":"%s"}""".formatted(name, baseUrl);
    }

    /** Same with an error threshold. */
    static String env(String name, String baseUrl, int errorThreshold) {
        return """
                {"name":"%s","baseUrl":"%s","errorThreshold":%d}""".formatted(name, baseUrl, errorThreshold);
    }

    /** Body for {@code /api/registrations}: HIGH criticality, two notification targets, the given environments. */
    static String registration(String appName, String... environments) {
        return registrationRaw("""
                {"name":"%s","description":"Orders API","ownerTeam":"payments","criticality":"HIGH",
                 "notificationTargets":["a@example.com","b@example.com"]}""".formatted(appName), environments);
    }

    /** Registration with a hand-written {@code application} object. */
    static String registrationRaw(String applicationJson, String... environments) {
        return """
                {"application":%s,"environments":[%s]}""".formatted(applicationJson, String.join(",", environments));
    }
}

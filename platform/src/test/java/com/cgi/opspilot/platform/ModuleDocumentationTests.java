package com.cgi.opspilot.platform;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.modulith.docs.Documenter;

import java.util.Optional;

class ModuleDocumentationTests {

    @Test
    void generatesModuleDocumentation() {
        ApplicationModules modules = ApplicationModules.of(PlatformApplication.class).verify();
        Documenter.DiagramOptions diagrams = Documenter.DiagramOptions.defaults()
                .withStyle(Documenter.DiagramOptions.DiagramStyle.UML)
                .withColorSelector(module -> Optional.of(switch (module.getIdentifier().toString()) {
                    case "registry" -> "#DBEAFE";
                    case "intake" -> "#CCFBF1";
                    case "anomaly" -> "#FEF3C7";
                    case "evidence" -> "#FFEDD5";
                    case "knowledge" -> "#EDE9FE";
                    case "investigation" -> "#FCE7F3";
                    default -> "#F1F5F9";
                }))
                .withSkinParam("backgroundColor", "#FFFFFF")
                .withSkinParam("shadowing", "false")
                .withSkinParam("roundCorner", "12")
                .withSkinParam("defaultFontName", "SansSerif")
                .withSkinParam("componentStyle", "rectangle")
                .withSkinParam("ArrowColor", "#475569");

        new Documenter(modules, Documenter.Options.defaults().withOutputFolder("target/spring-modulith-docs"))
                .writeDocumentation(diagrams, Documenter.CanvasOptions.defaults().revealInternals());
    }
}

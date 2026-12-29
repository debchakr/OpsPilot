package com.cgi.opspilot.platform.registry;

import com.cgi.opspilot.platform.registry.internal.ApplicationController;
import com.cgi.opspilot.platform.registry.internal.ApplicationControllerAdvice;
import com.cgi.opspilot.platform.registry.internal.ApplicationEntity;
import com.cgi.opspilot.platform.registry.internal.ApplicationRepository;
import com.cgi.opspilot.platform.registry.internal.ApplicationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ApplicationControllerTest {

    private ApplicationRepository repository;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        repository = mock(ApplicationRepository.class);
        mvc = MockMvcBuilders.standaloneSetup(new ApplicationController(new ApplicationService(repository)))
                .setControllerAdvice(new ApplicationControllerAdvice()).build();
    }

    @Test
    void createsAnApplicationWithDefaultsAndLocation() throws Exception {
        UUID id = UUID.randomUUID();
        when(repository.saveAndFlush(any(ApplicationEntity.class))).thenAnswer(invocation -> {
            ApplicationEntity app = invocation.getArgument(0);
            return app.toBuilder().id(id).build();
        });

        mvc.perform(post("/applications").contentType(MediaType.APPLICATION_JSON)
                .content("""
                {
                  "name": "orders",
                  "gitUrl": "git@github.com:acme/orders.git"
                }
                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/applications/" + id))
                .andExpect(jsonPath("$.gitUrl").value("git@github.com:acme/orders.git"))
                .andExpect(jsonPath("$.errorThreshold").value(20))
                .andExpect(jsonPath("$.enabled").value(true))
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.environments").doesNotExist());
    }

    @Test
    void putReplacesSettingsWithoutReplacingIdentityOrCreationTime() throws Exception {
        UUID id = UUID.randomUUID();
        ApplicationEntity app = ApplicationEntity.builder().id(id).name("orders")
                .gitUrl("https://github.com/acme/orders.git").errorThreshold(3).enabled(false).build();
        var createdAt = app.getCreatedAt();
        when(repository.findById(id)).thenReturn(Optional.of(app));
        when(repository.saveAndFlush(any(ApplicationEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        mvc.perform(put("/applications/" + id).contentType(MediaType.APPLICATION_JSON)
                .content("""
                {
                  "name": "orders-v2"
                }
                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.name").value("orders-v2"))
                .andExpect(jsonPath("$.gitUrl").doesNotExist())
                .andExpect(jsonPath("$.errorThreshold").value(20))
                .andExpect(jsonPath("$.enabled").value(true));
        ArgumentCaptor<ApplicationEntity> replacement = ArgumentCaptor.forClass(ApplicationEntity.class);
        verify(repository).saveAndFlush(replacement.capture());
        assertThat(replacement.getValue()).isNotSameAs(app);
        assertThat(replacement.getValue().getCreatedAt()).isEqualTo(createdAt);
        assertThat(app.getName()).isEqualTo("orders");
        assertThat(app.getGitUrl()).isEqualTo("https://github.com/acme/orders.git");
        assertThat(app.getErrorThreshold()).isEqualTo(3);
        assertThat(app.isEnabled()).isFalse();
    }

    @Test
    void validationMalformedJsonAndUnknownResourcesKeepTheirHttpStatus() throws Exception {
        mvc.perform(post("/applications").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"orders\",\"errorThreshold\":0}")).andExpect(status().isBadRequest());
        mvc.perform(post("/applications").contentType(MediaType.APPLICATION_JSON)
                .content("{")).andExpect(status().isBadRequest());
        mvc.perform(get("/applications/" + UUID.randomUUID())).andExpect(status().isNotFound());
        mvc.perform(get("/applications/not-a-uuid")).andExpect(status().isBadRequest());
    }
}

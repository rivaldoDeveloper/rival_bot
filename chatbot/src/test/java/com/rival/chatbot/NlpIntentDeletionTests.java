package com.rival.chatbot;

import com.rival.chatbot.controller.NlpTrainingController;
import com.rival.chatbot.domain.NlpIntentEntity;
import com.rival.chatbot.exception.GlobalExceptionHandler;
import com.rival.chatbot.repository.NlpIntentRepository;
import com.rival.chatbot.service.LocalVectorNlpService;
import com.rival.chatbot.service.NlpTrainingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Uma empresa só pode excluir as próprias diretrizes. Usa banco H2 em memória. */
@DataJpaTest(properties = {
        // Ignora o application.yml: o config server aponta para o banco real
        "spring.config.location=optional:classpath:/nao-existe/",
        "spring.cloud.config.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@ContextConfiguration(classes = NlpIntentDeletionTests.TestApp.class)
class NlpIntentDeletionTests {

    @EntityScan(basePackageClasses = NlpIntentEntity.class)
    @EnableJpaRepositories(basePackageClasses = NlpIntentRepository.class)
    @Import(NlpTrainingService.class)
    static class TestApp {
    }

    @MockBean
    private LocalVectorNlpService vectorService;
    @Autowired
    private NlpIntentRepository repository;
    @Autowired
    private NlpTrainingService service;

    private final UUID owner = UUID.randomUUID();
    private MockMvc mvc;
    private UUID intentId;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new NlpTrainingController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
        NlpIntentEntity intent = new NlpIntentEntity();
        intent.setTenantId(owner);
        intent.setName("saudacao");
        intent.setLanguage("pt");
        intent.setKeywords(new ArrayList<>(List.of("oi")));
        intent.setResponses(new ArrayList<>(List.of("Olá!")));
        intentId = repository.saveAndFlush(intent).getId();
    }

    @Test
    void donaExcluiAPropriaDiretriz() throws Exception {
        mvc.perform(delete("/api/v1/nlp/training/intents/{id}", intentId).header("X-Tenant-Id", owner))
                .andExpect(status().isNoContent());
        assertThat(repository.findById(intentId)).isEmpty();
    }

    @Test
    void outraEmpresaNaoExclui() throws Exception {
        mvc.perform(delete("/api/v1/nlp/training/intents/{id}", intentId).header("X-Tenant-Id", UUID.randomUUID()))
                .andExpect(status().isNotFound());
        assertThat(repository.findById(intentId)).isPresent();
    }

    @Test
    void semEmpresaNaoExclui() throws Exception {
        mvc.perform(delete("/api/v1/nlp/training/intents/{id}", intentId))
                .andExpect(status().isBadRequest());
        assertThat(repository.findById(intentId)).isPresent();
    }
}

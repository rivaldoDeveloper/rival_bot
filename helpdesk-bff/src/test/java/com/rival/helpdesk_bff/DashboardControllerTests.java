package com.rival.helpdesk_bff;

import com.rival.helpdesk_bff.client.ChatbotClient;
import com.rival.helpdesk_bff.client.UserClient;
import com.rival.helpdesk_bff.controller.DashboardController;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

class DashboardControllerTests {

    private final UserClient users = mock(UserClient.class);
    private final ChatbotClient chatbot = mock(ChatbotClient.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new DashboardController(users, chatbot)).build();

    @Test
    void resumoTrazSoOUsuarioDoLogin() throws Exception {
        UUID logged = UUID.randomUUID();
        when(users.getUserById(logged)).thenReturn(Map.of("name", "Maria"));
        when(chatbot.getActiveSessions()).thenReturn(List.of("conversa"));

        mvc.perform(get("/dashboard/summary/{id}", UUID.randomUUID()).header("X-User-Id", logged))
                .andExpect(jsonPath("$.userInfo.name").value("Maria"))
                .andExpect(jsonPath("$.activeSessions[0]").value("conversa"));
        mvc.perform(get("/dashboard/summary/{id}", logged))
                .andExpect(jsonPath("$.userInfo").isEmpty())
                .andExpect(jsonPath("$.activeSessions[0]").value("conversa"));
        org.mockito.Mockito.verify(users).getUserById(logged);
        verifyNoMoreInteractions(users);
    }
}

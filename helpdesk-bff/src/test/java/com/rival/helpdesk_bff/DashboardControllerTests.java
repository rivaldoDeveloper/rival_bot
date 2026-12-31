package com.rival.helpdesk_bff;

import com.rival.helpdesk_bff.client.ChatbotClient;
import com.rival.helpdesk_bff.client.UserClient;
import com.rival.helpdesk_bff.controller.DashboardController;
import com.rival.helpdesk_bff.exception.ApiExceptionHandler;
import feign.FeignException;
import feign.Request;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DashboardControllerTests {

    private final UserClient users = mock(UserClient.class);
    private final ChatbotClient chatbot = mock(ChatbotClient.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new DashboardController(users, chatbot))
            .setControllerAdvice(new ApiExceptionHandler()).build();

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

    @Test
    void repassaAPaginaDeConversas() throws Exception {
        when(chatbot.getSessionPage(20, "c1", "ana", true)).thenReturn(Map.of("total", 7));
        mvc.perform(get("/dashboard/sessions?size=20&cursor=c1&search=ana&withTotal=true"))
                .andExpect(jsonPath("$.total").value(7));
    }

    @Test
    void umaFalhaNaoViraListaVazia() throws Exception {
        int[][] cases = {{-1, 503}, {500, 503}, {400, 400}, {403, 403}};
        for (int[] expected : cases) {
            Request request = Request.create(Request.HttpMethod.GET, "/", Map.of(), null, StandardCharsets.UTF_8, null);
            when(chatbot.getSessionPage(50, null, null, false))
                    .thenThrow(new FeignException.FeignClientException(expected[0], "falha", request, null, Map.of()));
            mvc.perform(get("/dashboard/sessions")).andExpect(status().is(expected[1]));
            org.mockito.Mockito.reset(chatbot);
        }
    }
}

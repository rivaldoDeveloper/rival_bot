package com.rival.user_service_api;

import com.rival.user_service_api.controller.PaymentController;
import com.rival.user_service_api.controller.TenantController;
import com.rival.user_service_api.controller.UserController;
import com.rival.user_service_api.dto.payment.CheckoutResponseDTO;
import com.rival.user_service_api.entity.TenantEntity;
import com.rival.user_service_api.entity.UserEntity;
import com.rival.user_service_api.exception.GlobalExceptionHandler;
import com.rival.user_service_api.repository.PasswordHistoryRepository;
import com.rival.user_service_api.repository.TenantRepository;
import com.rival.user_service_api.repository.UserRepository;
import com.rival.user_service_api.service.PasswordChanger;
import com.rival.user_service_api.service.StripePaymentService;
import com.rival.user_service_api.service.TenantService;
import com.rival.user_service_api.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Cada utilizador só acede à própria empresa e ao próprio perfil. Repositórios simulados. */
class AccountIsolationTests {

    private static final String PROFILE = "{\"name\":\"Novo\",\"email\":\"maria@exemplo.com\"}";
    private static final String PASSWORD = "{\"currentPassword\":\"antiga\",\"newPassword\":\"nova-senha\"}";
    private static final String NEW_USER = "{\"name\":\"Ana\",\"email\":\"ana@exemplo.com\",\"password\":\"segredo\"}";

    private final TenantRepository tenants = mock(TenantRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final StripePaymentService payments = mock(StripePaymentService.class);
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private final UUID tenant = UUID.randomUUID();
    private final UUID otherTenant = UUID.randomUUID();
    private final UUID maria = UUID.randomUUID();
    private final UUID colleague = UUID.randomUUID();
    private final UserEntity user = new UserEntity();
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        TenantEntity entity = new TenantEntity("Loja", "1");
        ReflectionTestUtils.setField(entity, "id", tenant);
        ReflectionTestUtils.setField(user, "id", maria);
        user.setName("Maria");
        user.setEmail("maria@exemplo.com");
        user.setPassword(encoder.encode("antiga"));
        user.setTenant(entity);
        when(tenants.findById(tenant)).thenReturn(Optional.of(entity));
        when(users.findById(maria)).thenReturn(Optional.of(user));
        when(users.findByIdAndTenantId(maria, tenant)).thenReturn(Optional.of(user));
        when(users.findByTenantId(eq(tenant), any())).thenReturn(new PageImpl<>(List.of(user), PageRequest.of(0, 10), 1));
        when(users.save(any())).thenAnswer(call -> call.getArgument(0));

        mvc = MockMvcBuilders.standaloneSetup(new TenantController(new TenantService(tenants)),
                        new UserController(new UserService(users, tenants, encoder,
                                new PasswordChanger(mock(PasswordHistoryRepository.class), encoder))), new PaymentController(payments, null))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
                .build();
    }

    private ResultActions as(UUID loggedTenant, UUID loggedUser, MockHttpServletRequestBuilder request) throws Exception {
        if (loggedTenant != null) request.header("X-Tenant-Id", loggedTenant);
        if (loggedUser != null) request.header("X-User-Id", loggedUser);
        return mvc.perform(request);
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private String usersOf(UUID tenantId) {
        return "/api/tenants/" + tenantId + "/users";
    }

    @Test
    void listaSoAPropriaEmpresa() throws Exception {
        as(tenant, maria, get("/api/tenants")).andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1)).andExpect(jsonPath("$.content[0].name").value("Loja"));
        as(null, null, get("/api/tenants")).andExpect(status().isForbidden());
        verify(tenants, never()).findAll(any(org.springframework.data.domain.Pageable.class));
    }

    @Test
    void naoCriaNemVeUtilizadoresDeOutraEmpresa() throws Exception {
        as(otherTenant, maria, json(post(usersOf(tenant)), NEW_USER)).andExpect(status().isForbidden());
        as(null, null, json(post(usersOf(tenant)), NEW_USER)).andExpect(status().isForbidden());
        as(otherTenant, maria, get(usersOf(tenant))).andExpect(status().isForbidden());
        as(otherTenant, maria, get(usersOf(tenant) + "/" + maria)).andExpect(status().isForbidden());
        // ID de outra empresa pedido através da própria
        as(otherTenant, maria, get(usersOf(otherTenant) + "/" + maria)).andExpect(status().isForbidden());
        verify(users, never()).save(any());
    }

    @Test
    void criaEVeUtilizadoresDaPropriaEmpresa() throws Exception {
        as(tenant, maria, json(post(usersOf(tenant)), NEW_USER)).andExpect(status().isCreated());
        as(tenant, maria, get(usersOf(tenant))).andExpect(jsonPath("$.content[0].name").value("Maria"));
        as(tenant, maria, get(usersOf(tenant) + "/" + maria)).andExpect(jsonPath("$.name").value("Maria"));
    }

    @Test
    void soOProprioUtilizadorMudaPerfilESenha() throws Exception {
        String own = usersOf(tenant) + "/" + maria;
        for (String[] change : new String[][]{{"/profile", PROFILE}, {"/password", PASSWORD}}) {
            as(tenant, colleague, json(put(own + change[0]), change[1])).andExpect(status().isForbidden());
            as(otherTenant, maria, json(put(own + change[0]), change[1])).andExpect(status().isForbidden());
            as(tenant, null, json(put(own + change[0]), change[1])).andExpect(status().isForbidden());
        }
        verify(users, never()).save(any());

        as(tenant, maria, json(put(own + "/profile"), PROFILE)).andExpect(jsonPath("$.name").value("Novo"));
        as(tenant, maria, json(put(own + "/password"), PASSWORD)).andExpect(status().isOk());
        assertThat(encoder.matches("nova-senha", user.getPassword())).isTrue();
    }

    @Test
    void explicaPorQueOPedidoFoiRecusado() throws Exception {
        String own = "/api/tenants/" + tenant + "/users/" + maria;
        String[][] refused = {
                {"/password", PASSWORD.replace("antiga", "errada"), "A senha atual está incorreta."},
                {"/password", PASSWORD.replace("nova-senha", "antiga"), "A nova senha precisa ser diferente da atual."},
                {"/password", PASSWORD.replace("nova-senha", "123"), "A senha deve ter pelo menos 6 caracteres."},
                {"/password", PASSWORD.replace("nova-senha", "é".repeat(37)), "A senha é longa demais."},
                {"/profile", PROFILE.replace("maria", "ocupado"), "Este e-mail já está em uso."}
        };
        when(users.findByEmail("ocupado@exemplo.com")).thenReturn(Optional.of(new UserEntity()));
        for (String[] change : refused) {
            as(tenant, maria, json(put(own + change[0]), change[1]))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").value(change[2]));
        }
        assertThat(encoder.matches("antiga", user.getPassword())).isTrue();
    }

    @Test
    void pagamentoSoParaAPropriaEmpresa() throws Exception {
        String body = "{\"tenantId\":\"" + tenant + "\",\"priceId\":\"price_1\",\"embedded\":true}";
        as(otherTenant, maria, json(post("/api/payments/checkout"), body)).andExpect(status().isForbidden());
        verifyNoInteractions(payments);
        when(payments.createSubscriptionCheckout(any())).thenReturn(mock(CheckoutResponseDTO.class));
        as(tenant, maria, json(post("/api/payments/checkout"), body)).andExpect(status().isOk());
    }
}

package com.gplanet.commerce.integration;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import com.gplanet.commerce.entities.Usuario;
import com.gplanet.commerce.repositories.UsuarioRepository;
import com.gplanet.commerce.security.UsuarioDetallesService;

/**
 * Checks that visitors can't lock others out of the shared demo accounts.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
    "demo.protected-accounts=admin@example.com,john@example.com",
    "spring.datasource.url=jdbc:h2:mem:demo-accounts;DB_CLOSE_DELAY=-1"
})
class DemoAccountIntegrationTest {

  private static final String EMAIL = "john@example.com";
  private static final String PASSWORD = "password";

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private UsuarioRepository usuarioRepository;

  @Autowired
  private PasswordEncoder passwordEncoder;

  @Autowired
  private UsuarioDetallesService detallesService;

  private Long userId;

  @BeforeEach
  void setUp() {
    usuarioRepository.deleteAll();
    Usuario john = new Usuario();
    john.setNombre("John");
    john.setEmail(EMAIL);
    john.setPassword(passwordEncoder.encode(PASSWORD));
    john.setRol(Usuario.Role.USER);
    john.setFechaCreacion(LocalDateTime.now());
    userId = usuarioRepository.save(john).getId();
  }

  @Test
  void changingTheEmailIsRejected() throws Exception {
    mockMvc.perform(post("/usuarios/perfil").with(csrf()).with(user(detallesService.loadUserByUsername(EMAIL)))
        .param("nombre", "John").param("nuevoEmail", "other@example.com"))
        .andExpect(status().isOk())
        .andExpect(model().attribute("toastMessage", "The email of the demo accounts can't be changed"));

    assertTrue(usuarioRepository.findByEmail(EMAIL).isPresent());
  }

  @Test
  void changingThePasswordIsRejected() throws Exception {
    mockMvc.perform(post("/usuarios/password").with(csrf()).with(user(detallesService.loadUserByUsername(EMAIL)))
        .param("currentPassword", PASSWORD)
        .param("newPassword", "newPassword123").param("confirmPassword", "newPassword123"))
        .andExpect(status().isOk())
        .andExpect(model().attribute("toastMessage", "The password of the demo accounts can't be changed"));

    assertTrue(passwordEncoder.matches(PASSWORD,
        usuarioRepository.findByEmail(EMAIL).orElseThrow().getPassword()));
  }

  @Test
  void changingTheRoleIsRejectedAndKeepsTheRow() throws Exception {
    mockMvc.perform(post("/usuarios/admin/change-role/" + userId).with(csrf())
        .with(user("admin@example.com").roles("ADMIN")))
        .andExpect(status().isOk())
        .andExpect(model().attribute("toastType", "danger"))
        .andExpect(content().string(containsString(EMAIL)));

    assertEquals(Usuario.Role.USER, usuarioRepository.findByEmail(EMAIL).orElseThrow().getRol());
  }
}

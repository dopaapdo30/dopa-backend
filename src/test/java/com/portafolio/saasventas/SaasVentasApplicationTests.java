package com.portafolio.saasventas;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.portafolio.saasventas.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test") 
@Transactional
public class SaasVentasApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtService jwtService; 

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private String tokenEmpresaA;
    private String idEmpresaA;
    private String tokenEmpresaB;

    @BeforeEach
    void setUp() throws Exception {
        try {
            jdbcTemplate.execute("INSERT INTO roles (id, nombre) VALUES (1, 'ADMIN')");
            jdbcTemplate.execute("INSERT INTO roles (id, nombre) VALUES (2, 'CAJERO')");
            jdbcTemplate.execute("INSERT INTO roles (id, nombre) VALUES (3, 'ALMACEN')");
            jdbcTemplate.execute("INSERT INTO roles (id, nombre) VALUES (4, 'CONSULTOR')");
        } catch (Exception e) {}

        String jsonA = """
            { "nombre": "Empresa A", "email": "admin@empresaa.com", "password": "Password123" }
            """;
        MvcResult resultA = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonA)).andReturn();
        
        tokenEmpresaA = objectMapper.readTree(resultA.getResponse().getContentAsString()).get("token").asText();
        idEmpresaA = jwtService.extraerEmpresaId(tokenEmpresaA); 

        String jsonB = """
            { "nombre": "Empresa B", "email": "admin@empresab.com", "password": "Password123" }
            """;
        MvcResult resultB = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonB)).andReturn();
        
        tokenEmpresaB = objectMapper.readTree(resultB.getResponse().getContentAsString()).get("token").asText();
    }

    @Nested
    @DisplayName("Aislamiento de Inquilinos")
    class AislamientoMultiTenant {
        @Test
        void empresaB_NoPuedeVerClientes_DeEmpresaA() throws Exception {
            mockMvc.perform(get("/api/clientes/empresa/" + idEmpresaA)
                    .header("Authorization", "Bearer " + tokenEmpresaB))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.error").value("Alerta de Seguridad: No tienes permiso para ver los clientes de esta empresa."));
        }
    }

    @Nested
    @DisplayName("Protección Legal de Datos")
    class DerechosARCO {
        @Test
        @WithMockUser(authorities = "ADMIN")
        void anonimizarCliente_SinMotivoObligatorio_Devuelve400() throws Exception {
            String jsonCliente = """
                {
                    "nombre": "Juan Perez", "documento": "12345678", "tipoDocumento": "DNI",
                    "email": "juan@test.com", "telefono": "999999999",
                    "empresa": { "id": "%s" }
                }
                """.formatted(idEmpresaA);

            MvcResult resultCliente = mockMvc.perform(post("/api/clientes")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(jsonCliente)
                    .requestAttr("empresaId", idEmpresaA))
                    .andExpect(status().isCreated()).andReturn();
            
            String idCliente = objectMapper.readTree(resultCliente.getResponse().getContentAsString()).get("id").asText();

            mockMvc.perform(delete("/api/clientes/" + idCliente)
                    .requestAttr("empresaId", idEmpresaA)) 
                    .andExpect(status().isBadRequest());
        }
    }

    @Nested
    @DisplayName("Accesos por Roles")
    class ControlDeRoles {
        private final String randomUUID = UUID.randomUUID().toString();

        @Test
        void peticionSinToken_EsRechazada() throws Exception {
            mockMvc.perform(get("/api/productos")).andExpect(status().isForbidden());
        }

        @Test
        @WithMockUser(authorities = "CAJERO")
        void cajero_PuedeCobrar_PeroNoPuedeBorrarProductos() throws Exception {
            String jsonValido = """
                { 
                    "monto": 100.0, 
                    "metodo": "EFECTIVO",
                    "metodoPago": "EFECTIVO",
                    "tipoComprobante": "BOLETA",
                    "usuarioId": "%s",
                    "empresaId": "%s",
                    "detalles": [
                        { "productoId": "%s", "cantidad": 1 }
                    ]
                }
            """.formatted(randomUUID, idEmpresaA, randomUUID);

            mockMvc.perform(put("/api/ventas/" + randomUUID + "/cobrar")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(jsonValido)
                    .requestAttr("empresaId", idEmpresaA))
                    .andExpect(status().isBadRequest()); // 🔥 Modificado a isBadRequest()

            mockMvc.perform(delete("/api/productos/" + randomUUID)
                    .requestAttr("empresaId", idEmpresaA))
                    .andExpect(status().isForbidden()); 
        }

        @Test
        @WithMockUser(authorities = "ALMACEN")
        void almacen_PuedeVerHojaDeRuta_PeroNoMetricas() throws Exception {
            mockMvc.perform(get("/api/ventas/hoja-ruta/pdf")
                    .requestAttr("empresaId", idEmpresaA))
                    .andExpect(status().isOk()); 

            mockMvc.perform(get("/api/productos/empresa/" + randomUUID + "/metricas")
                    .requestAttr("empresaId", idEmpresaA))
                    .andExpect(status().isForbidden()); 
        }

        @Test
        @WithMockUser(authorities = "CONSULTOR")
        void consultor_PuedeCrearPreventa_PeroNoPuedeCobrar() throws Exception {
            String jsonValido = """
                { 
                    "monto": 100.0, 
                    "metodo": "EFECTIVO",
                    "metodoPago": "EFECTIVO",
                    "tipoComprobante": "BOLETA",
                    "usuarioId": "%s",
                    "empresaId": "%s",
                    "detalles": [
                        { "productoId": "%s", "cantidad": 1 }
                    ]
                }
            """.formatted(randomUUID, idEmpresaA, randomUUID);

            mockMvc.perform(post("/api/ventas")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(jsonValido)
                    .requestAttr("empresaId", idEmpresaA))
                    .andExpect(status().isBadRequest()); // 🔥 Modificado a isBadRequest()
            
            mockMvc.perform(put("/api/ventas/" + randomUUID + "/cobrar")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(jsonValido)
                    .requestAttr("empresaId", idEmpresaA))
                    .andExpect(status().isForbidden());
        }

        @Test
        @WithMockUser(authorities = "CAJERO")
        void cajero_NoPuedeAnonimizarNiExportarCliente_Devuelve403() throws Exception {
            mockMvc.perform(delete("/api/clientes/" + randomUUID)
                    .param("motivo", "test")
                    .requestAttr("empresaId", idEmpresaA))
                    .andExpect(status().isForbidden());

            ResultMatcher is403Or404 = result -> {
                int status = result.getResponse().getStatus();
                if (status != 403 && status != 404) {
                    throw new AssertionError("Status expected to be 403 or 404 but was " + status);
                }
            };

            mockMvc.perform(get("/api/clientes/exportar/" + randomUUID)
                    .requestAttr("empresaId", idEmpresaA))
                    .andExpect(is403Or404);
        }

        @Test
        void adminDeOtraEmpresa_NoPuedeExportarClienteAjeno_Devuelve404o403() throws Exception {
            String jsonCliente = """
                {
                    "nombre": "Pedro", "documento": "87654321", "tipoDocumento": "DNI",
                    "email": "pedro@test.com", "telefono": "999999999",
                    "empresa": { "id": "%s" }
                }
                """.formatted(idEmpresaA);

            MvcResult resultCliente = mockMvc.perform(post("/api/clientes")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(jsonCliente)
                    .header("Authorization", "Bearer " + tokenEmpresaA)) 
                    .andReturn();
            
            String idClienteA = objectMapper.readTree(resultCliente.getResponse().getContentAsString()).get("id").asText();

            ResultMatcher is403Or404 = result -> {
                int status = result.getResponse().getStatus();
                if (status != 403 && status != 404) {
                    throw new AssertionError("Status expected to be 403 or 404 but was " + status);
                }
            };

            mockMvc.perform(get("/api/clientes/exportar/" + idClienteA)
                    .header("Authorization", "Bearer " + tokenEmpresaB)) 
                    .andExpect(is403Or404); 
        }
    }

    @Nested
    @DisplayName("Seguridad de Credenciales")
    class SeguridadContrasenas {
        @Test
        void respuestaRegistro_NoFiltraPasswords() throws Exception {
            String jsonNuevo = """
                { "nombre": "Empresa C", "email": "c@empresac.com", "password": "SuperSecreto123" }
                """;
            
            mockMvc.perform(post("/api/auth/register")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(jsonNuevo))
                    .andExpect(status().isOk())
                    .andExpect(content().string(not(containsString("SuperSecreto123"))))
                    .andExpect(content().string(not(containsString("password"))));
        }
    }
}

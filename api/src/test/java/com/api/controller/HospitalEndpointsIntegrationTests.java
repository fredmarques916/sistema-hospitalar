package com.api.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
class HospitalEndpointsIntegrationTests {

    @Autowired
    private WebApplicationContext webApplicationContext;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
    }

    @Test
    @DisplayName("GET /pacientes deve retornar 200 OK com lista de pacientes")
    void deveRetornarListaDePacientes() throws Exception {
        mockMvc.perform(get("/pacientes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    @DisplayName("GET /profissionais deve retornar lista e permitir filtro por especialidade")
    void deveFiltrarProfissionaisPorEspecialidade() throws Exception {
        mockMvc.perform(get("/profissionais?especialidade=Cardiologia"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$[0].especialidade").value("Cardiologia"));
    }

    @Test
    @DisplayName("GET /quartos deve retornar lista e suportar filtro apenasDisponiveis=true")
    void deveRetornarListaDeQuartosEDisponiveis() throws Exception {
        mockMvc.perform(get("/quartos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());

        mockMvc.perform(get("/quartos?apenasDisponiveis=true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    @DisplayName("GET /consultas deve suportar filtros funcionais por profissional e ordenação de emergência por prioridade")
    void deveRetornarListaDeConsultasComFiltrosEOrdenacao() throws Exception {
        mockMvc.perform(get("/consultas"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());

        mockMvc.perform(get("/consultas?modalidade=EMERGENCIA&ordenarPorPrioridade=true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());

        mockMvc.perform(get("/consultas?profissionalId=1&situacao=AGENDADA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    @DisplayName("GET /internacoes deve retornar lista de internacoes")
    void deveRetornarListaDeInternacoes() throws Exception {
        mockMvc.perform(get("/internacoes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    @DisplayName("GET /indicadores deve retornar indicadores gerenciais completos")
    void deveRetornarIndicadoresGerenciais() throws Exception {
        mockMvc.perform(get("/indicadores"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalConsultasNoPeriodo").isNumber())
                .andExpect(jsonPath("$.atendimentosPorModalidade").isMap())
                .andExpect(jsonPath("$.quartos.totalQuartos").isNumber())
                .andExpect(jsonPath("$.atendimentosPorProfissional").isArray());

        mockMvc.perform(get("/indicadores/quartos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.disponiveis").isNumber());

        mockMvc.perform(get("/indicadores/atendimentos-por-modalidade"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ROTINA").isNumber());

        mockMvc.perform(get("/indicadores/atendimentos-por-profissional"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    @DisplayName("POST /consultas com profissional incompatível deve retornar 422 com ProblemDetail PROFISSIONAL_INCOMPATIVEL")
    void deveRetornarProblemDetailParaProfissionalIncompativel() throws Exception {
        String payload = """
                {
                  "pacienteId": 1,
                  "profissionalId": 1,
                  "dataConsulta": "2027-01-15",
                  "horario": "15:00:00",
                  "motivo": "Teste incompatibilidade",
                  "modalidade": "PROCEDIMENTO_CIRURGICO",
                  "tipoCirurgia": "Cirurgia Teste",
                  "salaCirurgica": "Sala Cirúrgica 01"
                }
                """;

        mockMvc.perform(post("/consultas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("PROFISSIONAL_INCOMPATIVEL"));
    }

    @Test
    @DisplayName("GET /pacientes/1/historico deve retornar histórico médico consolidado do paciente")
    void deveRetornarHistoricoMedicoConsolidadoDoPaciente() throws Exception {
        mockMvc.perform(get("/pacientes/1/historico"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paciente.id").value(1))
                .andExpect(jsonPath("$.consultas").isArray())
                .andExpect(jsonPath("$.internacoes").isArray())
                .andExpect(jsonPath("$.informacoesRelevantes").isArray());
    }

    @Test
    @DisplayName("DELETE /pacientes/1 com histórico médico deve retornar 422 preservando integridade")
    void deveBloquearExclusaoDePacienteComHistorico() throws Exception {
        mockMvc.perform(delete("/pacientes/1"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").isString());
    }

    @Test
    @DisplayName("GET /consultas com parâmetro de enum inválido deve retornar 400 ProblemDetail")
    void deveRetornarBadRequestParaParametroInvalido() throws Exception {
        mockMvc.perform(get("/consultas?situacao=INEXISTENTE"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Parâmetro Inválido"));
    }
}

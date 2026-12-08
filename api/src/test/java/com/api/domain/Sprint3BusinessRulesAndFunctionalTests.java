package com.api.domain;

import com.api.domain.exception.AtendimentoIndisponivelException;
import com.api.domain.exception.BusinessRuleException;
import com.api.domain.exception.ProfissionalIncompativelException;
import com.api.domain.exception.QuartoSemVagasException;
import com.api.domain.functional.CriterioFiltro;
import com.api.domain.functional.ProcessadorFuncional;
import com.api.domain.model.Consulta;
import com.api.domain.model.Internacao;
import com.api.domain.model.Paciente;
import com.api.domain.model.ProfissionalSaude;
import com.api.domain.model.Quarto;
import com.api.domain.model.enums.*;
import com.api.domain.repository.ConsultaRepository;
import com.api.domain.repository.InternacaoRepository;
import com.api.domain.repository.ProfissionalSaudeRepository;
import com.api.domain.repository.QuartoRepository;
import com.api.domain.service.ConsultaService;
import com.api.domain.service.IndicadoresService;
import com.api.domain.service.InternacaoService;
import com.api.domain.service.PacienteService;
import com.api.domain.service.ProfissionalSaudeService;
import com.api.domain.service.QuartoService;
import com.api.dto.request.ConsultaRequest;
import com.api.dto.request.InternacaoRequest;
import com.api.dto.request.QuartoRequest;
import com.api.dto.request.RegistrarAltaRequest;
import com.api.dto.response.AtendimentoPorProfissionalResponse;
import com.api.dto.response.ConsultaResponse;
import com.api.dto.response.IndicadoresGerenciaisResponse;
import com.api.dto.response.InternacaoResponse;
import com.api.dto.response.QuartoResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class Sprint3BusinessRulesAndFunctionalTests {

    @Mock
    private ConsultaRepository consultaRepository;
    @Mock
    private InternacaoRepository internacaoRepository;
    @Mock
    private QuartoRepository quartoRepository;
    @Mock
    private ProfissionalSaudeRepository profissionalRepository;
    @Mock
    private PacienteService pacienteService;
    @Mock
    private ProfissionalSaudeService profissionalService;
    @Mock
    private QuartoService quartoServiceMock;

    private ConsultaService consultaService;
    private InternacaoService internacaoService;
    private QuartoService quartoService;
    private IndicadoresService indicadoresService;

    private Paciente paciente1;
    private Paciente paciente2;
    private ProfissionalSaude clinico;
    private ProfissionalSaude cardiologista;
    private ProfissionalSaude cirurgiao1;
    private ProfissionalSaude cirurgiao2;
    private Quarto quartoIndividual;
    private Quarto quartoEnfermaria;
    private Quarto quartoManutencao;

    @BeforeEach
    void setUp() {
        consultaService = new ConsultaService(consultaRepository, pacienteService, profissionalService);
        internacaoService = new InternacaoService(internacaoRepository, pacienteService, profissionalService, quartoServiceMock, quartoRepository);
        quartoService = new QuartoService(quartoRepository);
        indicadoresService = new IndicadoresService(consultaRepository, quartoRepository, profissionalRepository);

        paciente1 = new Paciente("Maria da Silva", "111.222.333-44", LocalDate.of(1985, 4, 12), "31987654321", "Rua A", "maria@test.com");
        paciente1.setId(1L);
        paciente2 = new Paciente("João Pereira", "222.333.444-55", LocalDate.of(1990, 8, 25), "31991238877", "Rua B", "joao@test.com");
        paciente2.setId(2L);

        clinico = new ProfissionalSaude("Dr. Carlos Eduardo", "CRM/MG 48102", "3133445500", "medico@hospital.com", CategoriaProfissional.CLINICO_GERAL, null, null);
        clinico.setId(10L);
        cardiologista = new ProfissionalSaude("Dr. Roberto Drummond", "CRM/MG 31204", "3133445577", "roberto@hospital.com", CategoriaProfissional.ESPECIALISTA, "Cardiologia", null);
        cardiologista.setId(11L);
        cirurgiao1 = new ProfissionalSaude("Dr. Fernando Albuquerque", "CRM/MG 29811", "3133445599", "fernando@hospital.com", CategoriaProfissional.CIRURGIAO, null, "Cirurgia Geral");
        cirurgiao1.setId(12L);
        cirurgiao2 = new ProfissionalSaude("Dra. Beatriz Lima", "CRM/MG 33410", "3133445511", "beatriz@hospital.com", CategoriaProfissional.CIRURGIAO, null, "Cirurgia Ortopédica");
        cirurgiao2.setId(13L);

        quartoIndividual = new Quarto(101, 1, 1, TipoQuarto.INDIVIDUAL);
        quartoIndividual.setId(100L);
        quartoEnfermaria = new Quarto(102, 1, 2, TipoQuarto.ENFERMARIA);
        quartoEnfermaria.setId(101L);
        quartoManutencao = new Quarto(103, 1, 1, TipoQuarto.UTI);
        quartoManutencao.setId(102L);
        quartoManutencao.setSituacao(SituacaoQuarto.MANUTENCAO);
    }

    // =========================================================================
    // 1. PROFISSIONAIS, DISPONIBILIDADE E AGENDAMENTOS SIMULTÂNEOS
    // =========================================================================

    @Test
    @DisplayName("Deve agendar consulta com sucesso quando profissional e paciente estão disponíveis")
    void deveAgendarConsultaComSucessoQuandoDisponivel() {
        LocalDate data = LocalDate.of(2026, 12, 15);
        LocalTime horario = LocalTime.of(10, 0);

        when(pacienteService.buscarEntidadePorId(1L)).thenReturn(paciente1);
        when(profissionalService.buscarEntidadePorId(10L)).thenReturn(clinico);
        when(consultaRepository.findAll()).thenReturn(List.of());
        when(consultaRepository.save(any(Consulta.class))).thenAnswer(inv -> {
            Consulta c = inv.getArgument(0);
            c.setId(1L);
            return c;
        });

        ConsultaRequest request = new ConsultaRequest(
                1L, 10L, data, horario, "Avaliação geral", "Sem queixas",
                ModalidadeAtendimento.ROTINA, null, null, null, null, null, null, null, null
        );

        ConsultaResponse response = consultaService.agendarConsulta(request);
        assertNotNull(response);
        assertEquals(SituacaoConsulta.AGENDADA, response.situacao());
        assertEquals(10L, response.profissional().id());
    }

    @Test
    @DisplayName("Deve lançar AtendimentoIndisponivelException quando profissional já possui atendimento no mesmo horário")
    void deveImpedirProfissionalComDoisAtendimentosNoMesmoHorario() {
        LocalDate data = LocalDate.of(2026, 12, 15);
        LocalTime horario = LocalTime.of(10, 0);

        Consulta existente = new Consulta(paciente1, clinico, data, horario, "Rotina", ModalidadeAtendimento.ROTINA);
        existente.setId(50L);

        when(pacienteService.buscarEntidadePorId(2L)).thenReturn(paciente2);
        when(profissionalService.buscarEntidadePorId(10L)).thenReturn(clinico);
        when(consultaRepository.findAll()).thenReturn(List.of(existente));

        ConsultaRequest conflito = new ConsultaRequest(
                2L, 10L, data, horario, "Outro atendimento", null,
                ModalidadeAtendimento.ROTINA, null, null, null, null, null, null, null, null
        );

        assertThrows(AtendimentoIndisponivelException.class, () -> consultaService.agendarConsulta(conflito));
    }

    @Test
    @DisplayName("Deve permitir agendamento para o profissional se a consulta anterior naquele horário foi cancelada")
    void devePermitirHorarioAposCancelamentoAnterior() {
        LocalDate data = LocalDate.of(2026, 12, 15);
        LocalTime horario = LocalTime.of(10, 0);

        Consulta cancelada = new Consulta(paciente1, clinico, data, horario, "Rotina", ModalidadeAtendimento.ROTINA);
        cancelada.cancelar("Desistência");

        when(pacienteService.buscarEntidadePorId(2L)).thenReturn(paciente2);
        when(profissionalService.buscarEntidadePorId(10L)).thenReturn(clinico);
        when(consultaRepository.findAll()).thenReturn(List.of(cancelada));
        when(consultaRepository.save(any(Consulta.class))).thenAnswer(inv -> inv.getArgument(0));

        ConsultaRequest novo = new ConsultaRequest(
                2L, 10L, data, horario, "Nova consulta", null,
                ModalidadeAtendimento.ROTINA, null, null, null, null, null, null, null, null
        );

        assertDoesNotThrow(() -> consultaService.agendarConsulta(novo));
    }

    @Test
    @DisplayName("Deve lançar AtendimentoIndisponivelException quando paciente já possui atendimento simultâneo")
    void deveImpedirPacienteComDoisAtendimentosSimultaneos() {
        LocalDate data = LocalDate.of(2026, 12, 15);
        LocalTime horario = LocalTime.of(14, 0);

        Consulta existente = new Consulta(paciente1, clinico, data, horario, "Rotina", ModalidadeAtendimento.ROTINA);

        when(pacienteService.buscarEntidadePorId(1L)).thenReturn(paciente1);
        when(profissionalService.buscarEntidadePorId(11L)).thenReturn(cardiologista);
        when(consultaRepository.findAll()).thenReturn(List.of(existente));

        ConsultaRequest conflitoPaciente = new ConsultaRequest(
                1L, 11L, data, horario, "Avaliação cardíaca", null,
                ModalidadeAtendimento.ESPECIALIZADA, "Cardiologia", null, null, null, null, null, null, null
        );

        assertThrows(AtendimentoIndisponivelException.class, () -> consultaService.agendarConsulta(conflitoPaciente));
    }

    @Test
    @DisplayName("Deve lançar AtendimentoIndisponivelException quando sala cirúrgica já está reservada no mesmo período")
    void deveImpedirReservaConflitanteDeSalaCirurgica() {
        LocalDate data = LocalDate.of(2026, 12, 20);
        LocalTime horario1 = LocalTime.of(8, 0);
        LocalTime horario2 = LocalTime.of(8, 30); // dentro do mesmo período de 60 minutos

        Consulta cirurgiaExistente = new Consulta(paciente1, cirurgiao1, data, horario1, "Apendicectomia", ModalidadeAtendimento.PROCEDIMENTO_CIRURGICO);
        cirurgiaExistente.setTipoCirurgia("Apendicectomia");
        cirurgiaExistente.setSalaCirurgica("Sala Cirúrgica 01");

        when(pacienteService.buscarEntidadePorId(2L)).thenReturn(paciente2);
        when(profissionalService.buscarEntidadePorId(13L)).thenReturn(cirurgiao2);
        when(consultaRepository.findAll()).thenReturn(List.of(cirurgiaExistente));

        ConsultaRequest conflitoSala = new ConsultaRequest(
                2L, 13L, data, horario2, "Artroscopia", null,
                ModalidadeAtendimento.PROCEDIMENTO_CIRURGICO, null, null,
                "Artroscopia", "Sala Cirúrgica 01", "Procedimento joelho",
                LocalDateTime.of(data, horario2), "Jejum 8h", null
        );

        assertThrows(AtendimentoIndisponivelException.class, () -> consultaService.agendarConsulta(conflitoSala));
    }

    @Test
    @DisplayName("Deve permitir procedimento cirúrgico no mesmo horário em sala cirúrgica diferente")
    void devePermitirCirurgiaEmSalaDiferenteNoMesmoHorario() {
        LocalDate data = LocalDate.of(2026, 12, 20);
        LocalTime horario = LocalTime.of(8, 0);

        Consulta cirurgiaExistente = new Consulta(paciente1, cirurgiao1, data, horario, "Apendicectomia", ModalidadeAtendimento.PROCEDIMENTO_CIRURGICO);
        cirurgiaExistente.setTipoCirurgia("Apendicectomia");
        cirurgiaExistente.setSalaCirurgica("Sala Cirúrgica 01");

        when(pacienteService.buscarEntidadePorId(2L)).thenReturn(paciente2);
        when(profissionalService.buscarEntidadePorId(13L)).thenReturn(cirurgiao2);
        when(consultaRepository.findAll()).thenReturn(List.of(cirurgiaExistente));
        when(consultaRepository.save(any(Consulta.class))).thenAnswer(inv -> inv.getArgument(0));

        ConsultaRequest outraSala = new ConsultaRequest(
                2L, 13L, data, horario, "Artroscopia", null,
                ModalidadeAtendimento.PROCEDIMENTO_CIRURGICO, null, null,
                "Artroscopia", "Sala Cirúrgica 02", "Procedimento joelho",
                LocalDateTime.of(data, horario), "Jejum 8h", null
        );

        ConsultaResponse salva = consultaService.agendarConsulta(outraSala);
        assertEquals("Sala Cirúrgica 02", salva.salaCirurgica());
    }

    @Test
    @DisplayName("Deve lançar ProfissionalIncompativelException para especialidade incompatível ou não cirurgião")
    void deveLancarProfissionalIncompativelNaApiDeAgendamento() {
        LocalDate data = LocalDate.of(2026, 12, 16);
        LocalTime horario = LocalTime.of(11, 0);

        when(pacienteService.buscarEntidadePorId(1L)).thenReturn(paciente1);
        when(profissionalService.buscarEntidadePorId(10L)).thenReturn(clinico);
        when(consultaRepository.findAll()).thenReturn(List.of());

        ConsultaRequest reqEspecializada = new ConsultaRequest(
                1L, 10L, data, horario, "Avaliação", null,
                ModalidadeAtendimento.ESPECIALIZADA, "Cardiologia", null, null, null, null, null, null, null
        );
        assertThrows(ProfissionalIncompativelException.class, () -> consultaService.agendarConsulta(reqEspecializada));

        ConsultaRequest reqCirurgica = new ConsultaRequest(
                1L, 10L, data, horario, "Cirurgia", null,
                ModalidadeAtendimento.PROCEDIMENTO_CIRURGICO, null, null,
                "Apendicectomia", "Sala Cirúrgica 01", "Descrição", null, null, null
        );
        assertThrows(ProfissionalIncompativelException.class, () -> consultaService.agendarConsulta(reqCirurgica));
    }

    // =========================================================================
    // 2. INTERNAÇÕES, CAPACIDADE DE QUARTOS E ALTA
    // =========================================================================

    @Test
    @DisplayName("Deve internar paciente, atualizar ocupação e liberar vaga ao dar alta mantendo histórico")
    void deveInternarEAtualizarDisponibilidadeNaAltaMantendoHistorico() {
        when(pacienteService.buscarEntidadePorId(1L)).thenReturn(paciente1);
        when(profissionalService.buscarEntidadePorId(10L)).thenReturn(clinico);
        when(quartoServiceMock.buscarEntidadePorId(100L)).thenReturn(quartoIndividual);
        when(internacaoRepository.findByPacienteId(1L)).thenReturn(List.of());
        when(quartoRepository.save(any(Quarto.class))).thenAnswer(inv -> inv.getArgument(0));

        List<Internacao> bancoInternacoes = new ArrayList<>();
        when(internacaoRepository.save(any(Internacao.class))).thenAnswer(inv -> {
            Internacao i = inv.getArgument(0);
            if (i.getId() == null) {
                i.setId(1L);
                bancoInternacoes.add(i);
            }
            return i;
        });

        InternacaoRequest req = new InternacaoRequest(1L, 10L, 100L, LocalDateTime.now().minusHours(2), LocalDateTime.now().plusDays(2), "Observação clínica");
        InternacaoResponse criada = internacaoService.criarInternacao(req);

        assertTrue(criada.ativa());
        assertEquals(1, quartoIndividual.getQuantidadeOcupantes());
        assertEquals(SituacaoQuarto.OCUPADO, quartoIndividual.getSituacao());
        assertFalse(quartoIndividual.verificarDisponibilidade());

        // Registrar alta
        when(internacaoRepository.findById(1L)).thenReturn(Optional.of(bancoInternacoes.get(0)));
        InternacaoResponse alta = internacaoService.registrarAlta(1L, new RegistrarAltaRequest("Paciente recuperado"));

        assertFalse(alta.ativa());
        assertNotNull(alta.dataEntrada());
        assertNotNull(alta.dataEfetivaAlta());
        assertEquals(101, alta.quarto().numeroIdentificacao());
        assertEquals(0, quartoIndividual.getQuantidadeOcupantes());
        assertEquals(SituacaoQuarto.DISPONIVEL, quartoIndividual.getSituacao());
        assertTrue(quartoIndividual.verificarDisponibilidade());
    }

    @Test
    @DisplayName("Deve lançar QuartoSemVagasException ao tentar internar em quarto lotado ou em manutenção")
    void deveLancarQuartoSemVagasExceptionEmQuartoLotadoOuManutencao() {
        // Ocupa quarto individual até a capacidade máxima (1)
        quartoIndividual.adicionarOcupante();

        when(pacienteService.buscarEntidadePorId(1L)).thenReturn(paciente1);
        when(profissionalService.buscarEntidadePorId(10L)).thenReturn(clinico);
        when(internacaoRepository.findByPacienteId(1L)).thenReturn(List.of());

        when(quartoServiceMock.buscarEntidadePorId(100L)).thenReturn(quartoIndividual);
        InternacaoRequest reqLotado = new InternacaoRequest(1L, 10L, 100L, LocalDateTime.now(), null, "Lotado");
        assertThrows(QuartoSemVagasException.class, () -> internacaoService.criarInternacao(reqLotado));

        when(quartoServiceMock.buscarEntidadePorId(102L)).thenReturn(quartoManutencao);
        InternacaoRequest reqManutencao = new InternacaoRequest(1L, 10L, 102L, LocalDateTime.now(), null, "Manutenção");
        assertThrows(QuartoSemVagasException.class, () -> internacaoService.criarInternacao(reqManutencao));
    }

    @Test
    @DisplayName("Deve impedir internações simultâneas para o mesmo paciente lançando AtendimentoIndisponivelException")
    void deveImpedirInternacoesSimultaneasParaMesmoPaciente() {
        Internacao internacaoAtiva = new Internacao(paciente1, clinico, quartoIndividual, LocalDateTime.now().minusDays(1), null, "Em tratamento");
        internacaoAtiva.setId(5L);

        when(pacienteService.buscarEntidadePorId(1L)).thenReturn(paciente1);
        when(profissionalService.buscarEntidadePorId(10L)).thenReturn(clinico);
        when(quartoServiceMock.buscarEntidadePorId(101L)).thenReturn(quartoEnfermaria);
        when(internacaoRepository.findByPacienteId(1L)).thenReturn(List.of(internacaoAtiva));

        InternacaoRequest segundaInternacao = new InternacaoRequest(1L, 10L, 101L, LocalDateTime.now(), null, "Duplicada");
        assertThrows(AtendimentoIndisponivelException.class, () -> internacaoService.criarInternacao(segundaInternacao));
    }

    // =========================================================================
    // 3. INTERFACES FUNCIONAIS: FILTRAGEM, ORDENAÇÃO E INDICADORES GERENCIAIS
    // =========================================================================

    @Test
    @DisplayName("Deve filtrar consultas por paciente, profissional e situação e ordenar emergências por prioridade usando interfaces funcionais")
    void deveFiltrarConsultasEOrdenarEmergenciasPorPrioridade() {
        LocalDate hoje = LocalDate.of(2026, 12, 10);

        Consulta c1 = new Consulta(paciente1, clinico, hoje, LocalTime.of(9, 0), "Rotina", ModalidadeAtendimento.ROTINA);
        c1.setId(1L);
        c1.iniciarAtendimento();
        c1.concluir("OK");

        Consulta eBaixa = new Consulta(paciente1, clinico, hoje, LocalTime.of(10, 0), "Dor leve", ModalidadeAtendimento.EMERGENCIA);
        eBaixa.setId(2L);
        eBaixa.setPrioridadeEmergencia(PrioridadeEmergencia.BAIXA);

        Consulta eCritica = new Consulta(paciente2, clinico, hoje, LocalTime.of(10, 15), "Parada respiratória", ModalidadeAtendimento.EMERGENCIA);
        eCritica.setId(3L);
        eCritica.setPrioridadeEmergencia(PrioridadeEmergencia.CRITICA);

        Consulta eAlta = new Consulta(paciente2, cardiologista, hoje, LocalTime.of(10, 5), "Dor torácica intensa", ModalidadeAtendimento.EMERGENCIA);
        eAlta.setId(4L);
        eAlta.setPrioridadeEmergencia(PrioridadeEmergencia.ALTA);

        when(consultaRepository.findAll()).thenReturn(List.of(c1, eBaixa, eCritica, eAlta));

        // 1. Por paciente
        List<ConsultaResponse> doPaciente1 = consultaService.listarTodas(null, null, 1L, null, null, null, null, null, false);
        assertEquals(2, doPaciente1.size());

        // 2. Por profissional responsável
        List<ConsultaResponse> doCardio = consultaService.listarTodas(null, null, null, 11L, null, null, null, null, false);
        assertEquals(1, doCardio.size());
        assertEquals(4L, doCardio.get(0).id());

        // 3. Por situação
        List<ConsultaResponse> concluidas = consultaService.listarTodas(SituacaoConsulta.CONCLUIDA, null, null, null, null, null, null, null, false);
        assertEquals(1, concluidas.size());
        assertEquals(1L, concluidas.get(0).id());

        // 4. Emergências ordenadas por prioridade (CRITICA -> ALTA -> BAIXA)
        List<ConsultaResponse> emergenciasOrdenadas = consultaService.listarTodas(null, ModalidadeAtendimento.EMERGENCIA, null, null, null, null, null, null, true);
        assertEquals(3, emergenciasOrdenadas.size());
        assertEquals(PrioridadeEmergencia.CRITICA, emergenciasOrdenadas.get(0).prioridadeEmergencia());
        assertEquals(PrioridadeEmergencia.ALTA, emergenciasOrdenadas.get(1).prioridadeEmergencia());
        assertEquals(PrioridadeEmergencia.BAIXA, emergenciasOrdenadas.get(2).prioridadeEmergencia());

        // 5. Critério funcional composto customizado diretamente no ProcessadorFuncional
        CriterioFiltro<Consulta> criterioComposto = c -> c.getPaciente().getId().equals(2L);
        List<Consulta> apenasCriticasDoPaciente2 = ProcessadorFuncional.filtrar(
                List.of(c1, eBaixa, eCritica, eAlta),
                criterioComposto.e(c -> c.getPrioridadeEmergencia() == PrioridadeEmergencia.CRITICA)
        );
        assertEquals(1, apenasCriticasDoPaciente2.size());
        assertEquals(3L, apenasCriticasDoPaciente2.get(0).getId());
    }

    @Test
    @DisplayName("Deve consultar quartos disponíveis para internação usando interface funcional")
    void deveConsultarQuartosDisponiveisViaCriterioFuncional() {
        quartoIndividual.adicionarOcupante(); // Ocupado (1/1)
        // quartoEnfermaria está disponível (0/2)
        // quartoManutencao está em manutenção

        when(quartoRepository.findAll()).thenReturn(List.of(quartoIndividual, quartoEnfermaria, quartoManutencao));

        List<QuartoResponse> disponiveis = quartoService.listarTodos(null, null, true);
        assertEquals(1, disponiveis.size());
        assertEquals(102, disponiveis.get(0).numeroIdentificacao());
        assertTrue(disponiveis.get(0).disponivel());
    }

    @Test
    @DisplayName("Não deve permitir atualizar quarto individual para capacidade maior que uma vaga")
    void deveImpedirAumentoDeCapacidadeDeQuartoIndividual() {
        when(quartoRepository.findById(100L)).thenReturn(Optional.of(quartoIndividual));

        QuartoRequest request = new QuartoRequest(101, 1, 2, TipoQuarto.INDIVIDUAL);

        assertThrows(BusinessRuleException.class, () -> quartoService.atualizar(100L, request));
        assertEquals(1, quartoIndividual.getCapacidadeMaxima());
    }

    @Test
    @DisplayName("Deve calcular indicadores gerenciais por período, modalidade, quartos e profissional usando interfaces funcionais")
    void deveCalcularIndicadoresGerenciaisCorretamente() {
        LocalDate d1 = LocalDate.of(2026, 12, 1);
        LocalDate d2 = LocalDate.of(2026, 12, 10);
        LocalDate dFora = LocalDate.of(2026, 11, 15);

        Consulta c1 = new Consulta(paciente1, clinico, d1, LocalTime.of(9, 0), "Rotina", ModalidadeAtendimento.ROTINA);
        c1.iniciarAtendimento();
        c1.concluir("OK");

        Consulta c2 = new Consulta(paciente2, cardiologista, d2, LocalTime.of(10, 0), "Cardio", ModalidadeAtendimento.ESPECIALIZADA);
        c2.setEspecialidadeRequerida("Cardiologia");

        Consulta c3 = new Consulta(paciente1, clinico, d2, LocalTime.of(14, 0), "Urgência", ModalidadeAtendimento.EMERGENCIA);
        c3.setPrioridadeEmergencia(PrioridadeEmergencia.ALTA);

        Consulta cForaPeriodo = new Consulta(paciente2, cirurgiao1, dFora, LocalTime.of(8, 0), "Cirurgia antiga", ModalidadeAtendimento.PROCEDIMENTO_CIRURGICO);

        quartoIndividual.adicionarOcupante(); // Ocupado

        when(consultaRepository.findAll()).thenReturn(List.of(c1, c2, c3, cForaPeriodo));
        when(quartoRepository.findAll()).thenReturn(List.of(quartoIndividual, quartoEnfermaria, quartoManutencao));
        when(profissionalRepository.findAll()).thenReturn(List.of(clinico, cardiologista, cirurgiao1));

        IndicadoresGerenciaisResponse resumo = indicadoresService.gerarIndicadores(
                LocalDate.of(2026, 12, 1),
                LocalDate.of(2026, 12, 31)
        );

        assertEquals(3L, resumo.totalConsultasNoPeriodo());
        assertEquals(1L, resumo.consultasConcluidasNoPeriodo());

        Map<ModalidadeAtendimento, Long> porMod = resumo.atendimentosPorModalidade();
        assertEquals(1L, porMod.get(ModalidadeAtendimento.ROTINA));
        assertEquals(1L, porMod.get(ModalidadeAtendimento.ESPECIALIZADA));
        assertEquals(1L, porMod.get(ModalidadeAtendimento.EMERGENCIA));
        assertEquals(0L, porMod.get(ModalidadeAtendimento.PROCEDIMENTO_CIRURGICO));

        assertEquals(1L, resumo.quartos().disponiveis());
        assertEquals(1L, resumo.quartos().ocupados());
        assertEquals(1L, resumo.quartos().emManutencao());
        assertEquals(3L, resumo.quartos().totalQuartos());

        List<AtendimentoPorProfissionalResponse> porProf = resumo.atendimentosPorProfissional();
        assertEquals(3, porProf.size());
        assertEquals("Dr. Carlos Eduardo", porProf.get(0).nomeProfissional());
        assertEquals(2L, porProf.get(0).quantidadeAtendimentos());
        assertEquals("Dr. Roberto Drummond", porProf.get(1).nomeProfissional());
        assertEquals(1L, porProf.get(1).quantidadeAtendimentos());
        assertEquals("Dr. Fernando Albuquerque", porProf.get(2).nomeProfissional());
        assertEquals(0L, porProf.get(2).quantidadeAtendimentos());
    }
}

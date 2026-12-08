package com.api.domain.service;

import com.api.domain.exception.AtendimentoIndisponivelException;
import com.api.domain.exception.BusinessRuleException;
import com.api.domain.exception.ResourceNotFoundException;
import com.api.domain.functional.CriterioFiltro;
import com.api.domain.functional.ProcessadorFuncional;
import com.api.domain.functional.RegraValidacao;
import com.api.domain.model.Consulta;
import com.api.domain.model.Paciente;
import com.api.domain.model.ProfissionalSaude;
import com.api.domain.model.enums.ModalidadeAtendimento;
import com.api.domain.model.enums.PrioridadeEmergencia;
import com.api.domain.model.enums.SituacaoConsulta;
import com.api.domain.model.enums.StatusEmergencia;
import com.api.domain.repository.ConsultaRepository;
import com.api.dto.request.AtualizarSituacaoConsultaRequest;
import com.api.dto.request.ConsultaRequest;
import com.api.dto.response.ConsultaResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class ConsultaService {

    public static final Comparator<Consulta> POR_PRIORIDADE_EMERGENCIA = Comparator
            .comparingInt((Consulta c) -> c.getPrioridadeEmergencia() != null
                    ? c.getPrioridadeEmergencia().getNivel()
                    : 0)
            .reversed()
            .thenComparing(Consulta::getDataConsulta, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(Consulta::getHorario, Comparator.nullsLast(Comparator.naturalOrder()));

    public static final Comparator<Consulta> POR_DATA_HORARIO_DESC = Comparator
            .comparing(Consulta::getDataConsulta, Comparator.nullsLast(Comparator.reverseOrder()))
            .thenComparing(Consulta::getHorario, Comparator.nullsLast(Comparator.reverseOrder()));

    private final ConsultaRepository consultaRepository;
    private final PacienteService pacienteService;
    private final ProfissionalSaudeService profissionalService;

    public ConsultaService(ConsultaRepository consultaRepository,
                           PacienteService pacienteService,
                           ProfissionalSaudeService profissionalService) {
        this.consultaRepository = consultaRepository;
        this.pacienteService = pacienteService;
        this.profissionalService = profissionalService;
    }

    /**
     * Consulta genérica baseada em interfaces funcionais para filtragem e ordenação dinâmicas.
     */
    public List<ConsultaResponse> consultar(CriterioFiltro<Consulta> criterio, Comparator<Consulta> ordenador) {
        List<Consulta> filtradas = ProcessadorFuncional.filtrarEOrdenar(
                consultaRepository.findAll(),
                criterio,
                ordenador
        );
        return filtradas.stream().map(ConsultaResponse::from).toList();
    }

    public List<ConsultaResponse> listarTodas(SituacaoConsulta situacao,
                                              ModalidadeAtendimento modalidade,
                                              Long pacienteId,
                                              Long profissionalId,
                                              LocalDate dataConsulta,
                                              LocalDate dataInicio,
                                              LocalDate dataFim,
                                              StatusEmergencia statusEmergencia,
                                              Boolean ordenarPorPrioridade) {
        CriterioFiltro<Consulta> criterio = CriterioFiltro.sempreVerdadeiro();

        if (situacao != null) {
            criterio = criterio.e(c -> c.getSituacao() == situacao);
        }
        if (modalidade != null) {
            criterio = criterio.e(c -> c.getModalidade() == modalidade);
        }
        if (pacienteId != null) {
            criterio = criterio.e(c -> c.getPaciente() != null && pacienteId.equals(c.getPaciente().getId()));
        }
        if (profissionalId != null) {
            criterio = criterio.e(c -> c.getProfissional() != null && profissionalId.equals(c.getProfissional().getId()));
        }
        if (dataConsulta != null) {
            criterio = criterio.e(c -> dataConsulta.equals(c.getDataConsulta()));
        }
        if (dataInicio != null) {
            criterio = criterio.e(c -> c.getDataConsulta() != null && !c.getDataConsulta().isBefore(dataInicio));
        }
        if (dataFim != null) {
            criterio = criterio.e(c -> c.getDataConsulta() != null && !c.getDataConsulta().isAfter(dataFim));
        }
        if (statusEmergencia != null) {
            criterio = criterio.e(c -> c.getStatusEmergencia() == statusEmergencia);
        }

        Comparator<Consulta> ordenador = Boolean.TRUE.equals(ordenarPorPrioridade)
                ? POR_PRIORIDADE_EMERGENCIA
                : POR_DATA_HORARIO_DESC;

        return consultar(criterio, ordenador);
    }

    public ConsultaResponse buscarPorId(Long id) {
        return ConsultaResponse.from(buscarEntidadePorId(id));
    }

    public Consulta buscarEntidadePorId(Long id) {
        return consultaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Consulta com ID " + id + " não encontrada."));
    }

    @Transactional
    public ConsultaResponse agendarConsulta(ConsultaRequest request) {
        Paciente paciente = pacienteService.buscarEntidadePorId(request.pacienteId());
        ProfissionalSaude profissional = profissionalService.buscarEntidadePorId(request.profissionalId());

        Consulta consulta = new Consulta(
                paciente,
                profissional,
                request.dataConsulta(),
                request.horario(),
                request.motivo(),
                request.modalidade()
        );

        consulta.setObservacoes(request.observacoes());

        // Configuração de acordo com a modalidade
        if (request.modalidade() == ModalidadeAtendimento.ESPECIALIZADA) {
            consulta.setEspecialidadeRequerida(request.especialidadeRequerida());
        } else if (request.modalidade() == ModalidadeAtendimento.EMERGENCIA) {
            if (request.prioridadeEmergencia() != null) {
                consulta.setPrioridadeEmergencia(request.prioridadeEmergencia());
            } else {
                consulta.setPrioridadeEmergencia(PrioridadeEmergencia.MODERADA);
            }
        } else if (request.modalidade() == ModalidadeAtendimento.PROCEDIMENTO_CIRURGICO) {
            consulta.setTipoCirurgia(request.tipoCirurgia());
            consulta.setSalaCirurgica(request.salaCirurgica() != null ? request.salaCirurgica().trim() : null);
            consulta.setDescricaoProcedimento(request.descricaoProcedimento());
            if (request.dataHoraPrevista() != null) {
                consulta.setDataHoraPrevista(request.dataHoraPrevista());
            }
            consulta.setObservacoesPreOperatorias(request.observacoesPreOperatorias());
            consulta.setObservacoesPosOperatorias(request.observacoesPosOperatorias());
        }

        List<Consulta> consultasExistentes = consultaRepository.findAll();

        List<RegraValidacao<Consulta>> regrasAgendamento = List.of(
                Consulta::validarRegrasModalidade,
                nova -> {
                    if (nova.getModalidade() == ModalidadeAtendimento.PROCEDIMENTO_CIRURGICO) {
                        if (nova.getTipoCirurgia() == null || nova.getTipoCirurgia().isBlank()) {
                            throw new BusinessRuleException("Procedimento cirúrgico exige o tipo de cirurgia.");
                        }
                        if (nova.getSalaCirurgica() == null || nova.getSalaCirurgica().isBlank()) {
                            throw new BusinessRuleException("Procedimento cirúrgico exige a indicação da sala cirúrgica.");
                        }
                    }
                },
                nova -> {
                    boolean profissionalOcupado = ProcessadorFuncional.existe(
                            consultasExistentes,
                            existente -> existente.isAtivaParaAgenda()
                                    && existente.getProfissional() != null
                                    && existente.getProfissional().getId().equals(nova.getProfissional().getId())
                                    && nova.getDataConsulta().equals(existente.getDataConsulta())
                                    && nova.getHorario().equals(existente.getHorario())
                    );
                    if (profissionalOcupado) {
                        throw new AtendimentoIndisponivelException(
                                "O profissional " + nova.getProfissional().getNome()
                                        + " já possui um atendimento agendado para " + nova.getDataConsulta()
                                        + " às " + nova.getHorario() + "."
                        );
                    }
                },
                nova -> {
                    boolean pacienteOcupado = ProcessadorFuncional.existe(
                            consultasExistentes,
                            existente -> existente.isAtivaParaAgenda()
                                    && existente.getPaciente() != null
                                    && existente.getPaciente().getId().equals(nova.getPaciente().getId())
                                    && nova.getDataConsulta().equals(existente.getDataConsulta())
                                    && nova.getHorario().equals(existente.getHorario())
                    );
                    if (pacienteOcupado) {
                        throw new AtendimentoIndisponivelException(
                                "O paciente " + nova.getPaciente().getNome()
                                        + " já possui um atendimento simultâneo em " + nova.getDataConsulta()
                                        + " às " + nova.getHorario() + "."
                        );
                    }
                },
                nova -> {
                    if (nova.getModalidade() == ModalidadeAtendimento.PROCEDIMENTO_CIRURGICO) {
                        boolean salaReservada = ProcessadorFuncional.existe(
                                consultasExistentes,
                                existente -> existente.isAtivaParaAgenda() && nova.conflitaPeriodoCirurgicoCom(existente)
                        );
                        if (salaReservada) {
                            throw new AtendimentoIndisponivelException(
                                    "A sala cirúrgica \"" + nova.getSalaCirurgica()
                                            + "\" já está reservada para outro procedimento no mesmo período."
                            );
                        }
                    }
                }
        );

        ProcessadorFuncional.validar(consulta, regrasAgendamento);
        Consulta salva = consultaRepository.save(consulta);

        return ConsultaResponse.from(salva);
    }

    @Transactional
    public ConsultaResponse atualizarSituacao(Long id, AtualizarSituacaoConsultaRequest request) {
        Consulta consulta = buscarEntidadePorId(id);

        switch (request.novaSituacao()) {
            case CONFIRMADA -> consulta.confirmar();
            case EM_ATENDIMENTO -> consulta.iniciarAtendimento();
            case CONCLUIDA -> consulta.concluir(request.observacoes());
            case CANCELADA -> consulta.cancelar(request.observacoes());
            case NAO_COMPARECEU -> consulta.registrarNaoCompareceu();
            case AGENDADA -> {
                if (consulta.getSituacao() != SituacaoConsulta.AGENDADA) {
                    throw new BusinessRuleException("Uma consulta não pode ser reativada. Para um novo atendimento, crie um novo agendamento.");
                }
            }
        }

        if (request.observacoes() != null && !request.observacoes().trim().isEmpty()
                && request.novaSituacao() != SituacaoConsulta.CONCLUIDA
                && request.novaSituacao() != SituacaoConsulta.CANCELADA) {
            consulta.setObservacoes((consulta.getObservacoes() != null ? consulta.getObservacoes() + " | " : "") + request.observacoes());
        }

        Consulta atualizada = consultaRepository.save(consulta);
        return ConsultaResponse.from(atualizada);
    }

    @Transactional
    public void excluir(Long id) {
        Consulta consulta = buscarEntidadePorId(id);
        if (consulta.getSituacao() == SituacaoConsulta.CONCLUIDA) {
            throw new BusinessRuleException("Não é permitido excluir uma consulta que já foi concluída.");
        }
        consultaRepository.delete(consulta);
    }
}

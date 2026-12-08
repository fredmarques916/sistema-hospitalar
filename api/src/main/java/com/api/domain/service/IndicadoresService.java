package com.api.domain.service;

import com.api.domain.exception.BusinessRuleException;
import com.api.domain.functional.ClassificadorGrupo;
import com.api.domain.functional.CriterioFiltro;
import com.api.domain.functional.ProcessadorFuncional;
import com.api.domain.model.Consulta;
import com.api.domain.model.ProfissionalSaude;
import com.api.domain.model.Quarto;
import com.api.domain.model.enums.ModalidadeAtendimento;
import com.api.domain.model.enums.SituacaoConsulta;
import com.api.domain.model.enums.SituacaoQuarto;
import com.api.domain.repository.ConsultaRepository;
import com.api.domain.repository.ProfissionalSaudeRepository;
import com.api.domain.repository.QuartoRepository;
import com.api.dto.response.AtendimentoPorProfissionalResponse;
import com.api.dto.response.IndicadoresGerenciaisResponse;
import com.api.dto.response.QuartosIndicadorResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@Transactional(readOnly = true)
public class IndicadoresService {

    private final ConsultaRepository consultaRepository;
    private final QuartoRepository quartoRepository;
    private final ProfissionalSaudeRepository profissionalRepository;

    public IndicadoresService(ConsultaRepository consultaRepository,
                              QuartoRepository quartoRepository,
                              ProfissionalSaudeRepository profissionalRepository) {
        this.consultaRepository = consultaRepository;
        this.quartoRepository = quartoRepository;
        this.profissionalRepository = profissionalRepository;
    }

    public IndicadoresGerenciaisResponse gerarIndicadores(LocalDate dataInicio, LocalDate dataFim) {
        validarPeriodo(dataInicio, dataFim);

        List<Consulta> todasConsultas = consultaRepository.findAll();
        List<Quarto> todosQuartos = quartoRepository.findAll();
        List<ProfissionalSaude> todosProfissionais = profissionalRepository.findAll();

        CriterioFiltro<Consulta> filtroPeriodo = criarFiltroPeriodo(dataInicio, dataFim);

        long totalNoPeriodo = contarConsultasPorCriterio(todasConsultas, filtroPeriodo);
        long concluidasNoPeriodo = contarConsultasPorCriterio(
                todasConsultas,
                filtroPeriodo.e(c -> c.getSituacao() == SituacaoConsulta.CONCLUIDA)
        );

        Map<ModalidadeAtendimento, Long> porModalidade = calcularAtendimentosPorModalidade(todasConsultas, filtroPeriodo);
        QuartosIndicadorResponse quartosIndicador = calcularIndicadoresQuartos(todosQuartos);
        List<AtendimentoPorProfissionalResponse> porProfissional = calcularAtendimentosPorProfissional(
                todasConsultas,
                todosProfissionais,
                filtroPeriodo
        );

        return new IndicadoresGerenciaisResponse(
                dataInicio,
                dataFim,
                totalNoPeriodo,
                concluidasNoPeriodo,
                porModalidade,
                quartosIndicador,
                porProfissional
        );
    }

    public long contarConsultasNoPeriodo(LocalDate dataInicio, LocalDate dataFim, boolean apenasConcluidas) {
        validarPeriodo(dataInicio, dataFim);
        CriterioFiltro<Consulta> criterio = criarFiltroPeriodo(dataInicio, dataFim);
        if (apenasConcluidas) {
            criterio = criterio.e(c -> c.getSituacao() == SituacaoConsulta.CONCLUIDA);
        }
        return contarConsultasPorCriterio(consultaRepository.findAll(), criterio);
    }

    public Map<ModalidadeAtendimento, Long> obterAtendimentosPorModalidade(LocalDate dataInicio, LocalDate dataFim) {
        validarPeriodo(dataInicio, dataFim);
        return calcularAtendimentosPorModalidade(consultaRepository.findAll(), criarFiltroPeriodo(dataInicio, dataFim));
    }

    public QuartosIndicadorResponse obterIndicadoresQuartos() {
        return calcularIndicadoresQuartos(quartoRepository.findAll());
    }

    public List<AtendimentoPorProfissionalResponse> obterAtendimentosPorProfissional(LocalDate dataInicio, LocalDate dataFim) {
        validarPeriodo(dataInicio, dataFim);
        return calcularAtendimentosPorProfissional(
                consultaRepository.findAll(),
                profissionalRepository.findAll(),
                criarFiltroPeriodo(dataInicio, dataFim)
        );
    }

    /**
     * Métodos de processamento genérico usando interfaces funcionais (CriterioFiltro e ClassificadorGrupo).
     */
    public long contarConsultasPorCriterio(List<Consulta> consultas, CriterioFiltro<Consulta> criterio) {
        return ProcessadorFuncional.contar(consultas, criterio);
    }

    public <K> Map<K, Long> agruparConsultas(List<Consulta> consultas,
                                             CriterioFiltro<Consulta> criterio,
                                             ClassificadorGrupo<Consulta, K> classificador) {
        return ProcessadorFuncional.agruparEContar(consultas, criterio, classificador);
    }

    public Map<ModalidadeAtendimento, Long> calcularAtendimentosPorModalidade(List<Consulta> consultas,
                                                                              CriterioFiltro<Consulta> criterio) {
        Map<ModalidadeAtendimento, Long> contagem = agruparConsultas(
                consultas,
                criterio,
                Consulta::getModalidade
        );
        Map<ModalidadeAtendimento, Long> resultado = new EnumMap<>(ModalidadeAtendimento.class);
        for (ModalidadeAtendimento modalidade : ModalidadeAtendimento.values()) {
            resultado.put(modalidade, contagem.getOrDefault(modalidade, 0L));
        }
        return new LinkedHashMap<>(resultado);
    }

    public QuartosIndicadorResponse calcularIndicadoresQuartos(List<Quarto> quartos) {
        long disponiveis = ProcessadorFuncional.contar(quartos, Quarto::verificarDisponibilidade);
        long ocupados = ProcessadorFuncional.contar(quartos, q -> q.getSituacao() == SituacaoQuarto.OCUPADO);
        long emManutencao = ProcessadorFuncional.contar(quartos, q -> q.getSituacao() == SituacaoQuarto.MANUTENCAO);

        int totalLeitos = quartos.stream().mapToInt(Quarto::getCapacidadeMaxima).sum();
        int leitosOcupados = quartos.stream().mapToInt(Quarto::getQuantidadeOcupantes).sum();
        int leitosDisponiveis = Math.max(0, totalLeitos - leitosOcupados);
        double taxa = totalLeitos > 0 ? Math.round((leitosOcupados * 1000.0) / totalLeitos) / 10.0 : 0.0;

        return new QuartosIndicadorResponse(
                disponiveis,
                ocupados,
                emManutencao,
                quartos.size(),
                totalLeitos,
                leitosOcupados,
                leitosDisponiveis,
                taxa
        );
    }

    public List<AtendimentoPorProfissionalResponse> calcularAtendimentosPorProfissional(
            List<Consulta> consultas,
            List<ProfissionalSaude> profissionais,
            CriterioFiltro<Consulta> criterio) {
        CriterioFiltro<Consulta> criterioComProfissional = (criterio != null ? criterio : CriterioFiltro.<Consulta>sempreVerdadeiro())
                .e(c -> c.getProfissional() != null);

        Map<Long, Long> contagemPorId = agruparConsultas(
                consultas,
                criterioComProfissional,
                c -> c.getProfissional().getId()
        );

        Comparator<AtendimentoPorProfissionalResponse> ordenadorRanking = Comparator
                .comparingLong(AtendimentoPorProfissionalResponse::quantidadeAtendimentos)
                .reversed()
                .thenComparing(AtendimentoPorProfissionalResponse::nomeProfissional, Comparator.nullsLast(String::compareToIgnoreCase));

        List<AtendimentoPorProfissionalResponse> lista = profissionais.stream()
                .map(p -> new AtendimentoPorProfissionalResponse(
                        p.getId(),
                        p.getNome(),
                        p.getCategoria(),
                        p.getEspecialidade(),
                        contagemPorId.getOrDefault(p.getId(), 0L)
                ))
                .toList();

        return ProcessadorFuncional.filtrarEOrdenar(lista, CriterioFiltro.sempreVerdadeiro(), ordenadorRanking);
    }

    private CriterioFiltro<Consulta> criarFiltroPeriodo(LocalDate dataInicio, LocalDate dataFim) {
        CriterioFiltro<Consulta> filtro = CriterioFiltro.sempreVerdadeiro();
        if (dataInicio != null) {
            filtro = filtro.e(c -> c.getDataConsulta() != null && !c.getDataConsulta().isBefore(dataInicio));
        }
        if (dataFim != null) {
            filtro = filtro.e(c -> c.getDataConsulta() != null && !c.getDataConsulta().isAfter(dataFim));
        }
        return filtro;
    }

    private void validarPeriodo(LocalDate dataInicio, LocalDate dataFim) {
        if (dataInicio != null && dataFim != null && dataInicio.isAfter(dataFim)) {
            throw new BusinessRuleException("A data inicial do período não pode ser posterior à data final.");
        }
    }
}

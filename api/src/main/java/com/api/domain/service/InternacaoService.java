package com.api.domain.service;

import com.api.domain.exception.AtendimentoIndisponivelException;
import com.api.domain.exception.ResourceNotFoundException;
import com.api.domain.functional.CriterioFiltro;
import com.api.domain.functional.ProcessadorFuncional;
import com.api.domain.model.Internacao;
import com.api.domain.model.Paciente;
import com.api.domain.model.ProfissionalSaude;
import com.api.domain.model.Quarto;
import com.api.domain.repository.InternacaoRepository;
import com.api.domain.repository.QuartoRepository;
import com.api.dto.request.InternacaoRequest;
import com.api.dto.request.RegistrarAltaRequest;
import com.api.dto.response.InternacaoResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class InternacaoService {

    public static final Comparator<Internacao> POR_ENTRADA_RECENTE = Comparator
            .comparing(Internacao::getDataEntrada, Comparator.nullsLast(Comparator.reverseOrder()));

    private final InternacaoRepository internacaoRepository;
    private final PacienteService pacienteService;
    private final ProfissionalSaudeService profissionalService;
    private final QuartoService quartoService;
    private final QuartoRepository quartoRepository;

    public InternacaoService(InternacaoRepository internacaoRepository,
                             PacienteService pacienteService,
                             ProfissionalSaudeService profissionalService,
                             QuartoService quartoService,
                             QuartoRepository quartoRepository) {
        this.internacaoRepository = internacaoRepository;
        this.pacienteService = pacienteService;
        this.profissionalService = profissionalService;
        this.quartoService = quartoService;
        this.quartoRepository = quartoRepository;
    }

    /**
     * Consulta genérica baseada em interfaces funcionais para filtragem e ordenação dinâmicas.
     */
    public List<InternacaoResponse> consultar(CriterioFiltro<Internacao> criterio, Comparator<Internacao> ordenador) {
        List<Internacao> lista = ProcessadorFuncional.filtrarEOrdenar(
                internacaoRepository.findAll(),
                criterio,
                ordenador
        );
        return lista.stream().map(InternacaoResponse::from).toList();
    }

    public List<InternacaoResponse> listarTodas(Boolean apenasAtivas, Long pacienteId, Long profissionalId) {
        CriterioFiltro<Internacao> criterio = CriterioFiltro.sempreVerdadeiro();

        if (Boolean.TRUE.equals(apenasAtivas)) {
            criterio = criterio.e(Internacao::isAtiva);
        }
        if (pacienteId != null) {
            criterio = criterio.e(i -> i.getPaciente() != null && pacienteId.equals(i.getPaciente().getId()));
        }
        if (profissionalId != null) {
            criterio = criterio.e(i -> i.getProfissionalResponsavel() != null
                    && profissionalId.equals(i.getProfissionalResponsavel().getId()));
        }

        return consultar(criterio, POR_ENTRADA_RECENTE);
    }

    public InternacaoResponse buscarPorId(Long id) {
        return InternacaoResponse.from(buscarEntidadePorId(id));
    }

    public Internacao buscarEntidadePorId(Long id) {
        return internacaoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Internação com ID " + id + " não encontrada."));
    }

    @Transactional
    public InternacaoResponse criarInternacao(InternacaoRequest request) {
        Paciente paciente = pacienteService.buscarEntidadePorId(request.pacienteId());
        ProfissionalSaude profissional = profissionalService.buscarEntidadePorId(request.profissionalId());
        Quarto quarto = quartoService.buscarEntidadePorId(request.quartoId());

        boolean pacienteJaInternado = ProcessadorFuncional.existe(
                internacaoRepository.findByPacienteId(paciente.getId()),
                Internacao::isAtiva
        );
        if (pacienteJaInternado) {
            throw new AtendimentoIndisponivelException(
                    "O paciente " + paciente.getNome() + " já possui uma internação ativa. Registre a alta antes de uma nova internação."
            );
        }

        Internacao internacao = new Internacao(
                paciente,
                profissional,
                quarto,
                request.dataEntrada(),
                request.dataPrevistaAlta(),
                request.observacoes()
        );

        // Salva quarto atualizado com nova ocupação e internação
        quartoRepository.save(quarto);
        Internacao salva = internacaoRepository.save(internacao);

        return InternacaoResponse.from(salva);
    }

    @Transactional
    public InternacaoResponse registrarAlta(Long id, RegistrarAltaRequest request) {
        Internacao internacao = buscarEntidadePorId(id);
        String obsAlta = (request != null) ? request.observacoesAlta() : null;

        internacao.registrarAlta(obsAlta);

        quartoRepository.save(internacao.getQuarto());
        Internacao salva = internacaoRepository.save(internacao);

        return InternacaoResponse.from(salva);
    }
}

package com.api.domain.service;

import com.api.domain.exception.BusinessRuleException;
import com.api.domain.exception.ResourceNotFoundException;
import com.api.domain.functional.CriterioFiltro;
import com.api.domain.functional.ProcessadorFuncional;
import com.api.domain.model.Quarto;
import com.api.domain.model.enums.SituacaoQuarto;
import com.api.domain.model.enums.TipoQuarto;
import com.api.domain.repository.InternacaoRepository;
import com.api.domain.repository.QuartoRepository;
import com.api.dto.request.QuartoRequest;
import com.api.dto.response.QuartoResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class QuartoService {

    public static final Comparator<Quarto> POR_NUMERO = Comparator
            .comparing(Quarto::getNumeroIdentificacao, Comparator.nullsLast(Comparator.naturalOrder()));

    private final QuartoRepository quartoRepository;
    private final InternacaoRepository internacaoRepository;

    public QuartoService(QuartoRepository quartoRepository, InternacaoRepository internacaoRepository) {
        this.quartoRepository = quartoRepository;
        this.internacaoRepository = internacaoRepository;
    }

    /**
     * Consulta genérica baseada em interfaces funcionais para filtragem e ordenação dinâmicas.
     */
    public List<QuartoResponse> consultar(CriterioFiltro<Quarto> criterio, Comparator<Quarto> ordenador) {
        List<Quarto> filtrados = ProcessadorFuncional.filtrarEOrdenar(
                quartoRepository.findAll(),
                criterio,
                ordenador
        );
        return filtrados.stream().map(QuartoResponse::from).toList();
    }

    public List<QuartoResponse> listarTodos(SituacaoQuarto situacao, TipoQuarto tipoQuarto, Boolean apenasDisponiveis) {
        CriterioFiltro<Quarto> criterio = CriterioFiltro.sempreVerdadeiro();

        if (situacao != null) {
            criterio = criterio.e(q -> q.getSituacao() == situacao);
        }
        if (tipoQuarto != null) {
            criterio = criterio.e(q -> q.getTipoQuarto() == tipoQuarto);
        }
        if (Boolean.TRUE.equals(apenasDisponiveis)) {
            criterio = criterio.e(Quarto::verificarDisponibilidade);
        }

        return consultar(criterio, POR_NUMERO);
    }

    public QuartoResponse buscarPorId(Long id) {
        return QuartoResponse.from(buscarEntidadePorId(id));
    }

    public Quarto buscarEntidadePorId(Long id) {
        return quartoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Quarto com ID " + id + " não encontrado."));
    }

    @Transactional
    public QuartoResponse cadastrar(QuartoRequest request) {
        if (quartoRepository.existsByNumeroIdentificacao(request.numeroIdentificacao())) {
            throw new BusinessRuleException("Já existe um quarto com o número: " + request.numeroIdentificacao());
        }

        Quarto quarto = new Quarto(
                request.numeroIdentificacao(),
                request.andar(),
                request.capacidadeMaxima(),
                request.tipoQuarto()
        );

        Quarto salvo = quartoRepository.save(quarto);
        return QuartoResponse.from(salvo);
    }

    @Transactional
    public QuartoResponse atualizar(Long id, QuartoRequest request) {
        Quarto quarto = buscarEntidadePorId(id);

        if (!quarto.getNumeroIdentificacao().equals(request.numeroIdentificacao())
                && quartoRepository.existsByNumeroIdentificacao(request.numeroIdentificacao())) {
            throw new BusinessRuleException("Já existe outro quarto com o número: " + request.numeroIdentificacao());
        }

        if (request.capacidadeMaxima() < quarto.getQuantidadeOcupantes()) {
            throw new BusinessRuleException("A nova capacidade máxima (" + request.capacidadeMaxima()
                    + ") não pode ser menor que o número atual de pacientes internados (" + quarto.getQuantidadeOcupantes() + ").");
        }
        if (request.tipoQuarto() == TipoQuarto.INDIVIDUAL && request.capacidadeMaxima() > 1) {
            throw new BusinessRuleException("Quarto individual deve possuir capacidade máxima de 1 paciente.");
        }

        quarto.setNumeroIdentificacao(request.numeroIdentificacao());
        quarto.setAndar(request.andar());
        quarto.setCapacidadeMaxima(request.capacidadeMaxima());
        quarto.setTipoQuarto(request.tipoQuarto());
        quarto.validarConfiguracao();
        quarto.atualizarSituacao();

        return QuartoResponse.from(quartoRepository.save(quarto));
    }

    @Transactional
    public void alterarSituacao(Long id, SituacaoQuarto novaSituacao) {
        Quarto quarto = buscarEntidadePorId(id);
        if (novaSituacao == SituacaoQuarto.MANUTENCAO && quarto.getQuantidadeOcupantes() > 0) {
            throw new BusinessRuleException("Não é possível colocar em manutenção um quarto com pacientes internados.");
        }
        quarto.setSituacao(novaSituacao);
        if (novaSituacao != SituacaoQuarto.MANUTENCAO) {
            quarto.atualizarSituacao();
        }
        quartoRepository.save(quarto);
    }

    @Transactional
    public void excluir(Long id) {
        Quarto quarto = buscarEntidadePorId(id);
        if (quarto.getQuantidadeOcupantes() > 0) {
            throw new BusinessRuleException("Não é possível excluir um quarto com pacientes internados.");
        }
        if (!internacaoRepository.findByQuartoId(id).isEmpty()) {
            throw new BusinessRuleException("Não é possível excluir um quarto que possui histórico de internações registradas.");
        }
        quartoRepository.delete(quarto);
    }
}

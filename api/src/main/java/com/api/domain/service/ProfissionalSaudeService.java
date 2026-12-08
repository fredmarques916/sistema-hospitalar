package com.api.domain.service;

import com.api.domain.exception.BusinessRuleException;
import com.api.domain.exception.ResourceNotFoundException;
import com.api.domain.functional.CriterioFiltro;
import com.api.domain.functional.ProcessadorFuncional;
import com.api.domain.model.ProfissionalSaude;
import com.api.domain.model.enums.CategoriaProfissional;
import com.api.domain.repository.ConsultaRepository;
import com.api.domain.repository.InternacaoRepository;
import com.api.domain.repository.ProfissionalSaudeRepository;
import com.api.dto.request.ProfissionalSaudeRequest;
import com.api.dto.response.ProfissionalSaudeResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class ProfissionalSaudeService {

    private final ProfissionalSaudeRepository profissionalRepository;
    private final ConsultaRepository consultaRepository;
    private final InternacaoRepository internacaoRepository;

    public ProfissionalSaudeService(ProfissionalSaudeRepository profissionalRepository,
                                    ConsultaRepository consultaRepository,
                                    InternacaoRepository internacaoRepository) {
        this.profissionalRepository = profissionalRepository;
        this.consultaRepository = consultaRepository;
        this.internacaoRepository = internacaoRepository;
    }

    public List<ProfissionalSaudeResponse> consultar(CriterioFiltro<ProfissionalSaude> criterio,
                                                     Comparator<ProfissionalSaude> ordenador) {
        List<ProfissionalSaude> filtrados = ProcessadorFuncional.filtrarEOrdenar(
                profissionalRepository.findAll(),
                criterio,
                ordenador
        );
        return filtrados.stream().map(ProfissionalSaudeResponse::from).toList();
    }

    public List<ProfissionalSaudeResponse> listarTodos(CategoriaProfissional categoria, String especialidade) {
        CriterioFiltro<ProfissionalSaude> criterio = CriterioFiltro.sempreVerdadeiro();
        if (categoria != null) {
            criterio = criterio.e(p -> p.getCategoria() == categoria);
        }
        if (especialidade != null && !especialidade.trim().isEmpty()) {
            String alvo = especialidade.trim();
            criterio = criterio.e(p -> p.getEspecialidade() != null && p.getEspecialidade().equalsIgnoreCase(alvo));
        }
        return consultar(criterio, Comparator.comparing(ProfissionalSaude::getNome, Comparator.nullsLast(String::compareToIgnoreCase)));
    }

    public ProfissionalSaudeResponse buscarPorId(Long id) {
        return ProfissionalSaudeResponse.from(buscarEntidadePorId(id));
    }

    public ProfissionalSaude buscarEntidadePorId(Long id) {
        return profissionalRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Profissional de saúde com ID " + id + " não encontrado."));
    }

    @Transactional
    public ProfissionalSaudeResponse cadastrar(ProfissionalSaudeRequest request) {
        if (profissionalRepository.existsByRegistroProfissional(request.registroProfissional())) {
            throw new BusinessRuleException("Já existe um profissional cadastrado com o registro: " + request.registroProfissional());
        }

        ProfissionalSaude profissional = new ProfissionalSaude(
                request.nome(),
                request.registroProfissional(),
                request.telefone(),
                request.email(),
                request.categoria(),
                request.categoria() == CategoriaProfissional.ESPECIALISTA ? request.especialidade() : null,
                request.categoria() == CategoriaProfissional.CIRURGIAO ? request.atuacaoCirurgica() : null
        );

        ProfissionalSaude salvo = profissionalRepository.save(profissional);
        return ProfissionalSaudeResponse.from(salvo);
    }

    @Transactional
    public ProfissionalSaudeResponse atualizar(Long id, ProfissionalSaudeRequest request) {
        ProfissionalSaude profissional = buscarEntidadePorId(id);

        if (!profissional.getRegistroProfissional().equals(request.registroProfissional())
                && profissionalRepository.existsByRegistroProfissional(request.registroProfissional())) {
            throw new BusinessRuleException("Já existe outro profissional cadastrado com o registro: " + request.registroProfissional());
        }

        profissional.setNome(request.nome());
        profissional.setRegistroProfissional(request.registroProfissional());
        profissional.setTelefone(request.telefone());
        profissional.setEmail(request.email());
        // Define os atributos específicos antes da categoria para validar corretamente na transição
        profissional.setEspecialidade(request.categoria() == CategoriaProfissional.ESPECIALISTA ? request.especialidade() : null);
        profissional.setAtuacaoCirurgica(request.categoria() == CategoriaProfissional.CIRURGIAO ? request.atuacaoCirurgica() : null);
        profissional.setCategoria(request.categoria());

        return ProfissionalSaudeResponse.from(profissionalRepository.save(profissional));
    }

    @Transactional
    public void excluir(Long id) {
        ProfissionalSaude profissional = buscarEntidadePorId(id);
        if (!consultaRepository.findByProfissionalId(id).isEmpty()
                || !internacaoRepository.findByProfissionalResponsavelId(id).isEmpty()) {
            throw new BusinessRuleException("Não é possível remover este profissional pois ele possui atendimentos ou internações vinculadas no histórico.");
        }
        profissionalRepository.delete(profissional);
    }
}

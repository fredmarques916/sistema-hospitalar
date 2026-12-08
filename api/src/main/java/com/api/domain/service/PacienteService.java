package com.api.domain.service;

import com.api.domain.exception.BusinessRuleException;
import com.api.domain.exception.ResourceNotFoundException;
import com.api.domain.functional.CriterioFiltro;
import com.api.domain.functional.ProcessadorFuncional;
import com.api.domain.model.Consulta;
import com.api.domain.model.Internacao;
import com.api.domain.model.Paciente;
import com.api.domain.repository.ConsultaRepository;
import com.api.domain.repository.InternacaoRepository;
import com.api.domain.repository.PacienteRepository;
import com.api.dto.request.PacienteRequest;
import com.api.dto.response.ConsultaResponse;
import com.api.dto.response.HistoricoMedicoResponse;
import com.api.dto.response.InternacaoResponse;
import com.api.dto.response.PacienteResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class PacienteService {

    private final PacienteRepository pacienteRepository;
    private final ConsultaRepository consultaRepository;
    private final InternacaoRepository internacaoRepository;

    public PacienteService(PacienteRepository pacienteRepository,
                           ConsultaRepository consultaRepository,
                           InternacaoRepository internacaoRepository) {
        this.pacienteRepository = pacienteRepository;
        this.consultaRepository = consultaRepository;
        this.internacaoRepository = internacaoRepository;
    }

    public List<PacienteResponse> listarTodos() {
        return pacienteRepository.findAll().stream()
                .map(PacienteResponse::from)
                .toList();
    }

    public PacienteResponse buscarPorId(Long id) {
        return PacienteResponse.from(buscarEntidadePorId(id));
    }

    public Paciente buscarEntidadePorId(Long id) {
        return pacienteRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Paciente com ID " + id + " não encontrado."));
    }

    public HistoricoMedicoResponse consultarHistoricoMedico(Long pacienteId) {
        Paciente paciente = buscarEntidadePorId(pacienteId);

        List<Consulta> consultas = ProcessadorFuncional.filtrarEOrdenar(
                consultaRepository.findByPacienteId(pacienteId),
                CriterioFiltro.sempreVerdadeiro(),
                ConsultaService.POR_DATA_HORARIO_DESC
        );

        List<Internacao> internacoes = ProcessadorFuncional.filtrarEOrdenar(
                internacaoRepository.findByPacienteId(pacienteId),
                CriterioFiltro.sempreVerdadeiro(),
                InternacaoService.POR_ENTRADA_RECENTE
        );

        List<String> informacoesRelevantes = new ArrayList<>();
        consultas.stream()
                .filter(c -> c.getObservacoes() != null && !c.getObservacoes().isBlank())
                .forEach(c -> informacoesRelevantes.add("Consulta (" + c.getDataConsulta() + "): " + c.getObservacoes()));
        internacoes.stream()
                .filter(i -> i.getObservacoes() != null && !i.getObservacoes().isBlank())
                .forEach(i -> informacoesRelevantes.add("Internação (Quarto " + i.getQuarto().getNumeroIdentificacao() + "): " + i.getObservacoes()));

        return new HistoricoMedicoResponse(
                PacienteResponse.from(paciente),
                consultas.stream().map(ConsultaResponse::from).toList(),
                internacoes.stream().map(InternacaoResponse::from).toList(),
                consultas.size(),
                internacoes.size(),
                informacoesRelevantes
        );
    }

    @Transactional
    public PacienteResponse cadastrar(PacienteRequest request) {
        if (pacienteRepository.existsByCpf(request.cpf())) {
            throw new BusinessRuleException("Já existe um paciente cadastrado com o CPF: " + request.cpf());
        }

        Paciente paciente = new Paciente(
                request.nome(),
                request.cpf(),
                request.dataNascimento(),
                request.telefone(),
                request.endereco(),
                request.email()
        );

        Paciente salvo = pacienteRepository.save(paciente);
        return PacienteResponse.from(salvo);
    }

    @Transactional
    public PacienteResponse atualizar(Long id, PacienteRequest request) {
        Paciente paciente = buscarEntidadePorId(id);

        if (!paciente.getCpf().equals(request.cpf()) && pacienteRepository.existsByCpf(request.cpf())) {
            throw new BusinessRuleException("Já existe outro paciente cadastrado com o CPF: " + request.cpf());
        }

        paciente.setNome(request.nome());
        paciente.setCpf(request.cpf());
        paciente.setDataNascimento(request.dataNascimento());
        paciente.setTelefone(request.telefone());
        paciente.setEndereco(request.endereco());
        paciente.setEmail(request.email());

        return PacienteResponse.from(pacienteRepository.save(paciente));
    }

    @Transactional
    public void excluir(Long id) {
        Paciente paciente = buscarEntidadePorId(id);
        if (!consultaRepository.findByPacienteId(id).isEmpty() || !internacaoRepository.findByPacienteId(id).isEmpty()) {
            throw new BusinessRuleException("Não é possível remover este paciente pois ele possui consultas ou internações registradas no histórico médico.");
        }
        pacienteRepository.delete(paciente);
    }
}

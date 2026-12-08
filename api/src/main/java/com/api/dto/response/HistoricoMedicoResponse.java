package com.api.dto.response;

import java.util.List;

public record HistoricoMedicoResponse(
    PacienteResponse paciente,
    List<ConsultaResponse> consultas,
    List<InternacaoResponse> internacoes,
    int totalConsultas,
    int totalInternacoes,
    List<String> informacoesRelevantes
) {}

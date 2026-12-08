package com.api.dto.response;

import com.api.domain.model.enums.ModalidadeAtendimento;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public record IndicadoresGerenciaisResponse(
    LocalDate periodoInicio,
    LocalDate periodoFim,
    long totalConsultasNoPeriodo,
    long consultasConcluidasNoPeriodo,
    Map<ModalidadeAtendimento, Long> atendimentosPorModalidade,
    QuartosIndicadorResponse quartos,
    List<AtendimentoPorProfissionalResponse> atendimentosPorProfissional
) {}

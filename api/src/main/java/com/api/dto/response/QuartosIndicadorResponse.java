package com.api.dto.response;

public record QuartosIndicadorResponse(
    long disponiveis,
    long ocupados,
    long emManutencao,
    long totalQuartos,
    int totalLeitos,
    int leitosOcupados,
    int leitosDisponiveis,
    double taxaOcupacaoPercentual
) {}

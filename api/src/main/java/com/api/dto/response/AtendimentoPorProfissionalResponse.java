package com.api.dto.response;

import com.api.domain.model.enums.CategoriaProfissional;

public record AtendimentoPorProfissionalResponse(
    Long profissionalId,
    String nomeProfissional,
    CategoriaProfissional categoria,
    String especialidade,
    long quantidadeAtendimentos
) {}

package com.api.domain.functional;

/**
 * Interface funcional para extração de chave de agrupamento em indicadores e métricas gerenciais.
 */
@FunctionalInterface
public interface ClassificadorGrupo<T, K> {
    K classificar(T elemento);
}

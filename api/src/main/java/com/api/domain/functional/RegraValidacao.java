package com.api.domain.functional;

import java.util.Objects;

/**
 * Interface funcional para composição de regras de validação de negócio.
 */
@FunctionalInterface
public interface RegraValidacao<T> {

    void validar(T alvo);

    default RegraValidacao<T> eDepois(RegraValidacao<T> proxima) {
        Objects.requireNonNull(proxima, "A próxima regra de validação não pode ser nula.");
        return alvo -> {
            this.validar(alvo);
            proxima.validar(alvo);
        };
    }
}

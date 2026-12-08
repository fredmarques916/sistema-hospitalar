package com.api.domain.functional;

import java.util.Objects;

/**
 * Interface funcional para definição dinâmica e composicional de critérios de filtragem.
 */
@FunctionalInterface
public interface CriterioFiltro<T> {

    boolean testar(T elemento);

    default CriterioFiltro<T> e(CriterioFiltro<T> outro) {
        Objects.requireNonNull(outro, "O critério combinado não pode ser nulo.");
        return elemento -> this.testar(elemento) && outro.testar(elemento);
    }

    default CriterioFiltro<T> ou(CriterioFiltro<T> outro) {
        Objects.requireNonNull(outro, "O critério combinado não pode ser nulo.");
        return elemento -> this.testar(elemento) || outro.testar(elemento);
    }

    default CriterioFiltro<T> negar() {
        return elemento -> !this.testar(elemento);
    }

    static <T> CriterioFiltro<T> sempreVerdadeiro() {
        return elemento -> true;
    }
}

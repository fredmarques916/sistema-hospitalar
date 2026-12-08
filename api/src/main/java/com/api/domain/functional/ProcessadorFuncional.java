package com.api.domain.functional;

import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Motor funcional genérico para filtragem, ordenação, contagem, agrupamento e validação de coleções.
 * Evita a criação de métodos específicos e duplicados para cada combinação de critérios.
 */
public final class ProcessadorFuncional {

    private ProcessadorFuncional() {
    }

    public static <T> List<T> filtrar(Collection<T> registros, CriterioFiltro<T> criterio) {
        return filtrarEOrdenar(registros, criterio, null);
    }

    public static <T> List<T> filtrarEOrdenar(Collection<T> registros,
                                              CriterioFiltro<T> criterio,
                                              Comparator<T> ordenador) {
        if (registros == null || registros.isEmpty()) {
            return List.of();
        }
        CriterioFiltro<T> filtroEfetivo = criterio != null ? criterio : CriterioFiltro.sempreVerdadeiro();
        Stream<T> stream = registros.stream().filter(filtroEfetivo::testar);
        if (ordenador != null) {
            stream = stream.sorted(ordenador);
        }
        return stream.toList();
    }

    public static <T> long contar(Collection<T> registros, CriterioFiltro<T> criterio) {
        if (registros == null || registros.isEmpty()) {
            return 0L;
        }
        CriterioFiltro<T> filtroEfetivo = criterio != null ? criterio : CriterioFiltro.sempreVerdadeiro();
        return registros.stream().filter(filtroEfetivo::testar).count();
    }

    public static <T> boolean existe(Collection<T> registros, CriterioFiltro<T> criterio) {
        if (registros == null || registros.isEmpty()) {
            return false;
        }
        Objects.requireNonNull(criterio, "O critério de verificação não pode ser nulo.");
        return registros.stream().anyMatch(criterio::testar);
    }

    public static <T, K> Map<K, Long> agruparEContar(Collection<T> registros,
                                                     CriterioFiltro<T> criterio,
                                                     ClassificadorGrupo<T, K> classificador) {
        if (registros == null || registros.isEmpty()) {
            return Map.of();
        }
        Objects.requireNonNull(classificador, "O classificador de agrupamento não pode ser nulo.");
        CriterioFiltro<T> filtroEfetivo = criterio != null ? criterio : CriterioFiltro.sempreVerdadeiro();
        return registros.stream()
                .filter(filtroEfetivo::testar)
                .collect(Collectors.groupingBy(
                        classificador::classificar,
                        LinkedHashMap::new,
                        Collectors.counting()
                ));
    }

    public static <T> void validar(T alvo, List<RegraValidacao<T>> regras) {
        if (regras == null || regras.isEmpty()) {
            return;
        }
        RegraValidacao<T> cadeia = regras.stream()
                .reduce(ignored -> {}, RegraValidacao::eDepois);
        cadeia.validar(alvo);
    }
}

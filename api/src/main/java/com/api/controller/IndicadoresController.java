package com.api.controller;

import com.api.domain.model.enums.ModalidadeAtendimento;
import com.api.domain.service.IndicadoresService;
import com.api.dto.response.AtendimentoPorProfissionalResponse;
import com.api.dto.response.IndicadoresGerenciaisResponse;
import com.api.dto.response.QuartosIndicadorResponse;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/indicadores")
public class IndicadoresController {

    private final IndicadoresService indicadoresService;

    public IndicadoresController(IndicadoresService indicadoresService) {
        this.indicadoresService = indicadoresService;
    }

    @GetMapping
    public ResponseEntity<IndicadoresGerenciaisResponse> obterResumoGerencial(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim) {
        return ResponseEntity.ok(indicadoresService.gerarIndicadores(dataInicio, dataFim));
    }

    @GetMapping("/consultas-periodo")
    public ResponseEntity<Map<String, Object>> obterConsultasNoPeriodo(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim,
            @RequestParam(required = false, defaultValue = "false") boolean apenasConcluidas) {
        long quantidade = indicadoresService.contarConsultasNoPeriodo(dataInicio, dataFim, apenasConcluidas);
        return ResponseEntity.ok(Map.of(
                "dataInicio", dataInicio != null ? dataInicio.toString() : "",
                "dataFim", dataFim != null ? dataFim.toString() : "",
                "apenasConcluidas", apenasConcluidas,
                "quantidade", quantidade
        ));
    }

    @GetMapping("/atendimentos-por-modalidade")
    public ResponseEntity<Map<ModalidadeAtendimento, Long>> obterPorModalidade(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim) {
        return ResponseEntity.ok(indicadoresService.obterAtendimentosPorModalidade(dataInicio, dataFim));
    }

    @GetMapping("/quartos")
    public ResponseEntity<QuartosIndicadorResponse> obterIndicadoresQuartos() {
        return ResponseEntity.ok(indicadoresService.obterIndicadoresQuartos());
    }

    @GetMapping("/atendimentos-por-profissional")
    public ResponseEntity<List<AtendimentoPorProfissionalResponse>> obterPorProfissional(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim) {
        return ResponseEntity.ok(indicadoresService.obterAtendimentosPorProfissional(dataInicio, dataFim));
    }
}

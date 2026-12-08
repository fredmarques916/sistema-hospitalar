import { useState, useEffect, useCallback } from "react";
import Card from "../../components/Card/Card";
import { api } from "../../services/api";
import {
  formatCategoriaProfissional,
  formatModalidade
} from "../../utils/formatters";

const ORDEM_MODALIDADES = [
  "ROTINA",
  "ESPECIALIZADA",
  "EMERGENCIA",
  "PROCEDIMENTO_CIRURGICO"
];

const CORES_MODALIDADES = {
  ROTINA: "var(--primary)",
  ESPECIALIZADA: "var(--specialist)",
  EMERGENCIA: "var(--danger)",
  PROCEDIMENTO_CIRURGICO: "var(--surgery)"
};

function Indicadores() {
  const [dataInicio, setDataInicio] = useState("");
  const [dataFim, setDataFim] = useState("");
  const [indicadores, setIndicadores] = useState(null);
  const [carregando, setCarregando] = useState(true);
  const [erro, setErro] = useState("");

  const carregarIndicadores = useCallback(async (inicio = dataInicio, fim = dataFim) => {
    setCarregando(true);
    setErro("");
    try {
      const params = new URLSearchParams();
      if (inicio) params.append("dataInicio", inicio);
      if (fim) params.append("dataFim", fim);

      const dados = await api.getIndicadores(params.toString());
      setIndicadores(dados);
    } catch (err) {
      setErro(err.message || "Não foi possível carregar os indicadores gerenciais.");
    } finally {
      setCarregando(false);
    }
  }, [dataInicio, dataFim]);

  useEffect(() => {
    carregarIndicadores("", "");
  }, []);

  function handleFiltrar(e) {
    e.preventDefault();
    carregarIndicadores(dataInicio, dataFim);
  }

  function handleLimparPeriodo() {
    setDataInicio("");
    setDataFim("");
    carregarIndicadores("", "");
  }

  const quartos = indicadores?.quartos || {
    disponiveis: 0,
    ocupados: 0,
    emManutencao: 0,
    totalQuartos: 0,
    totalLeitos: 0,
    leitosOcupados: 0,
    leitosDisponiveis: 0,
    taxaOcupacaoPercentual: 0
  };

  const porModalidade = indicadores?.atendimentosPorModalidade || {};
  const totalModalidades = ORDEM_MODALIDADES.reduce(
    (acc, mod) => acc + Number(porModalidade[mod] || 0),
    0
  );
  const porProfissional = indicadores?.atendimentosPorProfissional || [];

  return (
    <div>
      <div className="ds-page-header">
        <div className="ds-page-title">
          <h1>Indicadores & Informações Gerenciais</h1>
          <p>Acompanhamento consolidado de atendimentos por período, modalidade, ocupação de quartos e produtividade clínica</p>
        </div>
      </div>

      {erro && <div className="ds-alert ds-alert-danger">{erro}</div>}

      {/* Filtro de Período */}
      <div className="ds-card" style={{ marginBottom: "24px" }}>
        <form
          onSubmit={handleFiltrar}
          style={{ display: "flex", gap: "16px", flexWrap: "wrap", alignItems: "flex-end" }}
        >
          <div className="ds-field" style={{ minWidth: "180px" }}>
            <label className="ds-label" htmlFor="indicadores-inicio">Data Inicial</label>
            <input
              id="indicadores-inicio"
              className="ds-input"
              type="date"
              value={dataInicio}
              onChange={(e) => setDataInicio(e.target.value)}
            />
          </div>

          <div className="ds-field" style={{ minWidth: "180px" }}>
            <label className="ds-label" htmlFor="indicadores-fim">Data Final</label>
            <input
              id="indicadores-fim"
              className="ds-input"
              type="date"
              value={dataFim}
              onChange={(e) => setDataFim(e.target.value)}
            />
          </div>

          <div style={{ display: "flex", gap: "8px" }}>
            <button type="submit" className="ds-btn ds-btn-primary">
              Consultar Período
            </button>
            <button type="button" onClick={handleLimparPeriodo} className="ds-btn ds-btn-secondary">
              Todo o Histórico
            </button>
          </div>
        </form>
      </div>

      {carregando ? (
        <div className="ds-card" style={{ padding: "40px", textAlign: "center", color: "var(--text-muted)" }}>
          Calculando indicadores hospitalares...
        </div>
      ) : (
        <>
          {/* Cards de Métricas Principais */}
          <div className="ds-stats-grid" style={{ marginBottom: "24px" }}>
            <Card
              titulo="Consultas no Período"
              valor={String(indicadores?.totalConsultasNoPeriodo ?? 0)}
              descricao={`${indicadores?.consultasConcluidasNoPeriodo ?? 0} atendimento(s) concluído(s)`}
              variante="primary"
            />
            <Card
              titulo="Quartos Disponíveis"
              valor={String(quartos.disponiveis)}
              descricao={`${quartos.leitosDisponiveis} de ${quartos.totalLeitos} leitos livres`}
              variante="success"
            />
            <Card
              titulo="Quartos Ocupados"
              valor={String(quartos.ocupados)}
              descricao={`${quartos.emManutencao} em manutenção • Ocupação: ${quartos.taxaOcupacaoPercentual}%`}
              variante={quartos.taxaOcupacaoPercentual > 75 ? "warning" : "default"}
            />
            <Card
              titulo="Corpo Clínico Monitorado"
              valor={String(porProfissional.length)}
              descricao={`Total de ${quartos.totalQuartos} quartos na unidade`}
            />
          </div>

          {/* Atendimentos por Modalidade */}
          <div className="ds-card" style={{ marginBottom: "24px" }}>
            <div className="ds-card-header">
              <div className="ds-card-title">
                <span>Atendimentos por Modalidade</span>
                <span className="ds-badge" style={{ background: "#f1f5f9", color: "#475569" }}>
                  Total: {totalModalidades}
                </span>
              </div>
            </div>

            <div style={{ display: "grid", gridTemplateColumns: "repeat(auto-fit, minmax(220px, 1fr))", gap: "16px", padding: "8px 0" }}>
              {ORDEM_MODALIDADES.map((mod) => {
                const qtd = Number(porModalidade[mod] || 0);
                const pct = totalModalidades > 0 ? Math.round((qtd / totalModalidades) * 100) : 0;
                return (
                  <div
                    key={mod}
                    style={{
                      padding: "16px",
                      borderRadius: "var(--radius-md)",
                      border: "1px solid var(--border-subtle)",
                      background: "var(--bg-app)"
                    }}
                  >
                    <div style={{ display: "flex", justifyContent: "space-between", alignItems: "baseline", marginBottom: "8px" }}>
                      <span style={{ fontSize: "0.85rem", fontWeight: 600, color: "var(--text-body)" }}>
                        {formatModalidade(mod)}
                      </span>
                      <strong className="tabular-nums" style={{ fontSize: "1.25rem", color: "var(--text-main)" }}>
                        {qtd}
                      </strong>
                    </div>
                    <div
                      style={{
                        height: "7px",
                        borderRadius: "999px",
                        background: "var(--bg-surface-elevated)",
                        overflow: "hidden"
                      }}
                    >
                      <div
                        style={{
                          height: "100%",
                          width: `${pct}%`,
                          background: CORES_MODALIDADES[mod],
                          borderRadius: "999px",
                          transition: "width 0.3s ease"
                        }}
                      />
                    </div>
                    <div style={{ fontSize: "0.75rem", color: "var(--text-muted)", marginTop: "6px" }}>
                      {pct}% dos atendimentos no período
                    </div>
                  </div>
                );
              })}
            </div>
          </div>

          {/* Atendimentos por Profissional */}
          <div className="ds-card">
            <div className="ds-card-header">
              <div className="ds-card-title">
                <span>Atendimentos por Profissional</span>
              </div>
            </div>

            <div className="ds-table-container">
              <table className="ds-table">
                <thead>
                  <tr>
                    <th>Profissional</th>
                    <th>Categoria</th>
                    <th>Especialidade</th>
                    <th>Quantidade de Atendimentos</th>
                  </tr>
                </thead>
                <tbody>
                  {porProfissional.length === 0 ? (
                    <tr>
                      <td colSpan="4" style={{ textAlign: "center", padding: "30px", color: "var(--text-muted)" }}>
                        Nenhum profissional cadastrado para exibição de indicadores.
                      </td>
                    </tr>
                  ) : (
                    porProfissional.map((item) => (
                      <tr key={item.profissionalId}>
                        <td>
                          <strong>{item.nomeProfissional}</strong>
                        </td>
                        <td>
                          <span className="ds-badge" style={{ background: "#f1f5f9", color: "#334155" }}>
                            {formatCategoriaProfissional(item.categoria)}
                          </span>
                        </td>
                        <td>{item.especialidade || "Clínica Geral / Cirurgia"}</td>
                        <td>
                          <strong className="tabular-nums" style={{ color: "var(--primary)", fontSize: "1rem" }}>
                            {item.quantidadeAtendimentos}
                          </strong>
                        </td>
                      </tr>
                    ))
                  )}
                </tbody>
              </table>
            </div>
          </div>
        </>
      )}
    </div>
  );
}

export default Indicadores;

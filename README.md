# Sistema de Informação Hospitalar

> **Trabalho Prático - Programação Modular**  
> Pontifícia Universidade Católica de Minas Gerais (PUC Minas)  
> Bacharelado em Engenharia de Software — **Sprint 3: Robustez, Exceções, Interfaces Funcionais, Indicadores e Testes**

Este projeto é uma solução full-stack para gestão de atendimentos, internações, leitos hospitalares e corpo clínico, desenvolvida com arquitetura em camadas no backend (**Spring Boot 4**, **Java 25**, **SQLite**) e interface moderna e responsiva no frontend (**React 19**, **Vite**).

---

## 📋 Sumário
- [Arquitetura e Tecnologias](#-arquitetura-e-tecnologias)
- [Justificativa Técnica da Persistência de Dados](#-justificativa-técnica-da-persistência-de-dados)
- [Regras de Negócio](#-regras-de-negócio)
- [Endpoints da API REST](#-endpoints-da-api-rest)
- [Estrutura do Projeto](#-estrutura-do-projeto)
- [Como Executar o Backend](#-como-executar-o-backend)
- [Como Executar o Frontend](#-como-executar-o-frontend)
- [Executando os Testes Automatizados](#-executando-os-testes-automatizados)
- [Diagrama de Classes](#-diagrama-de-classes)

---

## 🛠 Arquitetura e Tecnologias

### Backend (`/api`)
- **Java 25 LTS**
- **Spring Boot 4.1.2**
  - Spring Web MVC
  - Spring Data JPA
  - Jakarta Validation
  - Problem Details (RFC 9457) para tratamento semântico de erros
- **SQLite 3** (`hospital.db`) via `sqlite-jdbc` e `hibernate-community-dialects`
- **JUnit 5 / MockMvc** para testes unitários e de integração

### Frontend (`/interface`)
- **React 19**
- **Vite 8**
- **React Router 7**
- Design System hospitalar com foco em usabilidade, micro-interações táteis e feedback contextual em tempo real.

---

## 🗄 Justificativa Técnica da Persistência de Dados

A persistência do sistema foi implementada utilizando um **banco de dados relacional (SQLite 3)** integrado via **Spring Data JPA / Hibernate**:

1. **Adequação ao Modelo Relacional**: O domínio hospitalar possui relacionamentos estruturados e fortemente acoplados (`Paciente`, `ProfissionalSaude`, `Consulta`, `Internacao`, `Quarto` e `Usuario`), nos quais a integridade referencial, chaves estrangeiras e restrições de unicidade (`CPF`, `CRM`, número do quarto e e-mail) são essenciais para impedir inconsistências clínicas e administrativas.
2. **Garantia de Consistência Transacional (ACID)**: Operações críticas — como alocar um paciente em um quarto respeitando a capacidade máxima, liberar o leito na alta hospitalar e impedir conflitos simultâneos de agenda ou sala cirúrgica — dependem de transações atômicas (`@Transactional`), nativamente suportadas por bancos relacionais.
3. **Escolha do SQLite e Portabilidade**: O SQLite foi escolhido como SGBD relacional embarcado por persistir todos os dados em um único arquivo local (`api/hospital.db`), eliminando a necessidade de provisionar servidores externos ou contêineres para execução e avaliação local do sistema. Como todo o acesso a dados é abstraído pelo **Spring Data JPA**, o projeto mantém portabilidade direta para **PostgreSQL** ou **MySQL** em ambiente de produção apenas substituindo o driver JDBC e o dialeto em `application.properties`, sem alterações nas regras de negócio.

---

## 🩺 Regras de Negócio

### 1. Categorias de Profissionais da Saúde
- **Médico Clínico Geral**: Realiza consultas de rotina, avaliações iniciais e pode encaminhar pacientes para atendimento especializado.
- **Médico Especialista**: Atua em área médica específica (ex: *Cardiologia, Neurologia, Ortopedia*). O sistema valida a presença da especialidade e permite filtragem por área.
- **Cirurgião**: Habilitado para procedimentos cirúrgicos, exigindo registro de atuação cirúrgica no cadastro.

### 2. Modalidades de Atendimento
- **Consulta de Rotina**: Avaliação geral com médico responsável e anotações pós-atendimento.
- **Consulta Especializada**: Requer validação estrita — **o médico alocado deve possuir especialidade compatível com a solicitada**, caso contrário a API rejeita a requisição.
- **Atendimento de Emergência**: Classificação de prioridade (*Baixa, Moderada, Alta e Crítica*) e rastreamento de status (*Aguardando Avaliação, Em Andamento e Concluído*).
- **Procedimento Cirúrgico**: Exige obrigatoriamente um profissional cirurgião habilitado, datas prevista e efetiva, observações pré e pós-operatórias.
  - **Regra de Ouro**: *Não é permitido registrar um procedimento cirúrgico como concluído se ele não tiver sido iniciado.*

### 3. Ciclo de Vida e Situação das Consultas
As consultas possuem transições de estado controladas:
- `AGENDADA` pode ser confirmada ou iniciar atendimento.
- `CONFIRMADA` pode iniciar atendimento ou registrar cancelamento/não comparecimento.
- `EM_ATENDIMENTO` pode ser concluída ou cancelada.
- Consultas também podem assumir `CANCELADA` ou `NAO_COMPARECEU`, estados que não podem ser reativados; um novo atendimento exige um novo agendamento.
- **Incompatibilidades bloqueadas**:
  - Uma consulta não pode ser concluída antes de iniciar o atendimento.
  - Uma consulta em atendimento não pode voltar para `CONFIRMADA`.
  - Uma consulta `CONCLUIDA` nunca pode voltar para `AGENDADA`.
  - Uma consulta `CANCELADA` não pode ser marcada como `CONCLUIDA` sem um novo agendamento.

### 4. Quartos e Controle de Leitos
- Tipos de quarto: `INDIVIDUAL`, `ENFERMARIA` e `UTI`.
- Quarto individual possui capacidade máxima de 1 paciente.
- O sistema bloqueia internações se a capacidade máxima for atingida ou se o quarto estiver em `MANUTENCAO` (`QuartoSemVagasException`).
- Um mesmo paciente não pode possuir duas internações ativas simultaneamente (`AtendimentoIndisponivelException`).
- Ao registrar **alta hospitalar**, a vaga no quarto é automaticamente liberada e o histórico completo (entrada, saída e quarto utilizado) é preservado.

### 5. Disponibilidade, Conflitos e Exceções Personalizadas (Sprint 3)
- **Conflito de profissional**: um profissional não pode ter dois atendimentos ativos no mesmo dia e horário (`AtendimentoIndisponivelException` — HTTP `409`).
- **Conflito de paciente**: um paciente não pode ter dois atendimentos simultâneos (`AtendimentoIndisponivelException` — HTTP `409`).
- **Reserva de sala cirúrgica**: um procedimento cirúrgico não pode ser agendado se a sala cirúrgica já estiver reservada no mesmo período (`AtendimentoIndisponivelException` — HTTP `409`).
- **Incompatibilidade profissional**: atendimento especializado sem especialidade compatível ou cirurgia sem cirurgião habilitado lançam `ProfissionalIncompativelException` (HTTP `422`).
- **Quarto sem vagas**: tentativa de internação em quarto lotado ou em manutenção lança `QuartoSemVagasException` (HTTP `409`).

### 6. Interfaces Funcionais, Filtragem Dinâmica e Indicadores Gerenciais (Sprint 3)
- O pacote `com.api.domain.functional` define as interfaces funcionais `CriterioFiltro<T>`, `ClassificadorGrupo<T, K>` e `RegraValidacao<T>`, combinadas com `Comparator<T>` no motor `ProcessadorFuncional`.
- Filtragem combinável sem métodos duplicados (por paciente, profissional, situação, modalidade, período e disponibilidade de quartos) e ordenação dinâmica de emergências por prioridade (`CRITICA` → `ALTA` → `MODERADA` → `BAIXA`).
- Indicadores gerenciais calculados via interfaces funcionais: consultas no período, atendimentos por modalidade, quartos disponíveis/ocupados e atendimentos por profissional.

---

## 🚀 Endpoints da API REST

A API roda por padrão na porta `8080` com CORS liberado para o frontend (`http://localhost:5173`).

| Método | Endpoint | Descrição |
| :--- | :--- | :--- |
| `POST` | `/auth/login` | Autentica usuário com e-mail e senha no SQLite |
| `POST` | `/auth/cadastro` | Cadastra novo operador/médico com senha hasheada |
| `GET` | `/pacientes` | Lista todos os pacientes |
| `GET` | `/pacientes/{id}/historico` | Retorna o histórico médico consolidado do paciente (consultas, internações e observações) |
| `POST` | `/pacientes` | Cadastra novo paciente |
| `GET` | `/profissionais` | Lista profissionais (suporta `?categoria=` e `?especialidade=`) |
| `POST` | `/profissionais` | Cadastra novo profissional |
| `GET` | `/consultas` | Lista consultas com filtros combináveis (`?situacao=`, `?modalidade=`, `?pacienteId=`, `?profissionalId=`, `?dataInicio=`, `?dataFim=`, `?ordenarPorPrioridade=true`) |
| `POST` | `/consultas` | Agenda consulta/atendimento com validação de conflitos e sala cirúrgica |
| `PATCH` | `/consultas/{id}/situacao` | Atualiza situação (`CONFIRMADA`, `EM_ATENDIMENTO`, `CONCLUIDA`, `CANCELADA`, `NAO_COMPARECEU`) |
| `GET` | `/quartos` | Lista quartos (suporta `?situacao=`, `?tipoQuarto=`, `?apenasDisponiveis=true`) |
| `POST` | `/quartos` | Cria novo quarto hospitalar |
| `PATCH` | `/quartos/{id}/situacao` | Altera status (ex: colocar em manutenção) |
| `GET` | `/internacoes` | Lista internações (suporta `?apenasAtivas=true`, `?pacienteId=`, `?profissionalId=`) |
| `POST` | `/internacoes` | Realiza internação, impede duplicidade simultânea e ocupa leito no quarto |
| `PATCH` | `/internacoes/{id}/alta` | Registra alta do paciente e libera leito |
| `GET` | `/indicadores` | Retorna resumo gerencial completo (suporta `?dataInicio=` e `?dataFim=`) |
| `GET` | `/indicadores/consultas-periodo` | Quantidade de consultas em determinado período |
| `GET` | `/indicadores/atendimentos-por-modalidade` | Quantidade de atendimentos agrupados por modalidade |
| `GET` | `/indicadores/quartos` | Quantidade de quartos disponíveis, ocupados, em manutenção e taxa de ocupação |
| `GET` | `/indicadores/atendimentos-por-profissional` | Quantidade de atendimentos agrupados por profissional |

---

## 📁 Estrutura do Projeto

```text
sistema-hospitalar/
├── api/                               # Backend Spring Boot
│   ├── src/main/java/com/api/
│   │   ├── config/                    # CORS e Carga Inicial de Dados (DataInitializer)
│   │   ├── controller/                # Controllers REST e GlobalExceptionHandler (RFC 9457)
│   │   ├── domain/
│   │   │   ├── exception/             # Exceções personalizadas (AtendimentoIndisponivel, ProfissionalIncompativel, QuartoSemVagas)
│   │   │   ├── functional/            # Interfaces funcionais (CriterioFiltro, ClassificadorGrupo, RegraValidacao, ProcessadorFuncional)
│   │   │   ├── model/                 # Entidades JPA (Paciente, ProfissionalSaude, Consulta, etc.)
│   │   │   ├── repository/            # Repositórios Spring Data JPA
│   │   │   └── service/               # Serviços de domínio e IndicadoresService
│   │   └── dto/                       # Records de Request e Response com Bean Validation
│   ├── src/test/                      # Testes unitários de regras e testes de integração
│   ├── pom.xml                        # Dependências Maven
│   └── mvnw.cmd / mvnw                # Maven Wrapper
├── docs/                              # Documentações e Diagramas
│   └── Diagrama de Classes/           # Diagrama em Draw.io (XML e PDF)
├── interface/                         # Frontend React + Vite
│   ├── src/
│   │   ├── components/                # Componentes (Sidebar, Header, Card)
│   │   ├── pages/                     # Telas (Dashboard, Consultas, Internações, etc.)
│   │   ├── services/api.js            # Integração com a API REST
│   │   └── styles/                    # Design System CSS
│   └── package.json
└── README.md
```

---

## ☕ Como Executar o Backend

1. Certifique-se de ter o **Java 25** instalado:
   ```bash
   java -version
   ```

2. Acesse a pasta `/api` e inicie a aplicação com o Maven Wrapper:
   * **No Windows (PowerShell/CMD):**
     ```powershell
     cd api
     .\mvnw.cmd spring-boot:run
     ```
   * **No Linux/macOS:**
     ```bash
     cd api
     ./mvnw spring-boot:run
     ```

3. A API será iniciada em `http://localhost:8080`.  
   *O banco SQLite `hospital.db` será criado e populado automaticamente com registros de exemplo no primeiro início.*

---

## 💻 Como Executar o Frontend

1. Certifique-se de ter o **Node.js (v18+)** instalado:
   ```bash
   node -v
   ```

2. Acesse a pasta `/interface` e instale as dependências (se necessário):
   ```bash
   cd interface
   npm install
   ```

3. Inicie o servidor de desenvolvimento:
   ```bash
   npm run dev
   ```

4. Acesse no navegador:
   `http://localhost:5173`

---

## 🧪 Executando os Testes Automatizados

Para rodar todos os testes unitários de regras de negócio e de integração da API:

```powershell
cd api
.\mvnw.cmd test
```

O comando executará **44 testes automatizados** cobrindo:
- Validação de especialidade para consultas especializadas e exigência de cirurgião (`ProfissionalIncompativelException`).
- Verificação de disponibilidade do profissional, impedimento de atendimentos simultâneos para o mesmo paciente e conflito de sala cirúrgica (`AtendimentoIndisponivelException`).
- Bloqueio de conclusão de cirurgia não iniciada e de regressão de estados em consultas concluídas/canceladas/faltas.
- Controle de capacidade máxima, bloqueio de quarto lotado/em manutenção (`QuartoSemVagasException`), impedimento de internações simultâneas para o mesmo paciente e liberação de vagas na alta.
- Filtragem combinável, ordenação de emergências por prioridade e cálculo de indicadores gerenciais via interfaces funcionais.
- Testes de integração de todos os endpoints HTTP (`/auth`, `/pacientes`, `/profissionais`, `/quartos`, `/consultas`, `/internacoes`, `/indicadores`) via `MockMvc`.

---

## 📐 Diagrama de Classes

O diagrama de classes completo da Sprint 2 pode ser visualizado e editado diretamente no [Draw.io / diagrams.net](https://app.diagrams.net/):
- Arquivo: [`docs/Diagrama de Classes/Diagrama de Classes - Sistema Hospitalar.xml`](./docs/Diagrama%20de%20Classes/Diagrama%20de%20Classes%20-%20Sistema%20Hospitalar.xml)

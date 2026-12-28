# KAIROS — Status do Projeto

## 1. Identificação

| Informação | Valor |
|---|---|
| Projeto | KAIROS (nome provisório; anteriormente denominado TIKADO) |
| Desenvolvedor | Gustavo Amaral |
| Última atualização | 28/12/2026 |
| Fase atual | Evolução funcional e UX do MVP web para uso diário exclusivamente local (`V14`) |
| Atividade atual | KR-020 — Consolidação pós-teste (`V13` e `V14`): correções em Insights, Diário/Revisão, Heatmap, Recuperação de senha, Treinos integrados à Rotina, Conclusão antecipada de hábitos e redesign de Metas/Progresso/Exercícios/Insights |
| Etapa atual | Implementação concluída, `70` testes Maven (`69` aprovados, `0` falhas, `1` ignorado exclusivo de PostgreSQL), migrações `V13` e `V14` aplicadas no PostgreSQL 17.9 local (`127.0.0.1:54329`) e aplicação ativa em `http://127.0.0.1:8080`. |
| Situação | Integrado e publicado na branch **`main`** (`e2780ef`, `origin/main`). Aguardando ajustes finos apontados por Gustavo após uso real. [Evidências](HANDOFF.md#kr-020--diário-heatmaps-recuperação-de-senha-treinos-integrados-e-redesign-ux-v13v14) |

## 2. Ambiente de desenvolvimento

| Componente | Configuração |
|---|---|
| Sistema operacional | Windows |
| IDE | IntelliJ IDEA |
| Linguagem | Java |
| JDK | Eclipse Temurin 21.0.13.1 |
| Build system | Maven 3.10.3 via Wrapper 3.3.4 |
| Git | 2.56.1.windows.2 |
| Branch principal | main |
| Frameworks | Spring Boot 4.2.1, Spring Security, Spring Data JPA e Flyway |
| Banco de dados | PostgreSQL dedicado. H2 somente na suíte de testes. |
| Repositório local | Inicializado |
| Repositório remoto | https://github.com/gustavoamaralv/kairos.git (`origin/main`) |
| Codificação do PROJECT_STATUS.md | UTF-8 verificada |

## 3. Histórico de atividades

### KR-020 — Diário, Heatmaps, Recuperação de senha, Treinos integrados e Redesign UX (`V13` e `V14`)

- **Data:** 28/12/2026 (branch `feat/kr0171-insights`, sobre `4d592b5` / `V12`).
- **Correções em Insights e Histórico:** atividades marcadas como `MISSED` hoje antes do horário programado passam a aparecer imediatamente em Insights; tarefas sem `scheduledDate` (`DONE`/`MISSED`) entram pela data real; corrigida mensagem contraditória em *Motivos de não realização*; proteção defensiva em `ActivityHistory`.
- **Migração `V13__daily_journal_and_reviews.sql`:** novo módulo `br.com.kairos.journal` (**Diário** rápido com humor 1–5, energia 1–5, notas, destaques e ajustes + **Revisão semanal**), endpoints `GET /api/insights/heatmap` (Mensal/Anual), insights por categoria, recordes do período e correlação com humor e energia.
- **Migração `V14__password_reset_and_workout_plans.sql`:** fluxo **Esqueci minha senha** com código de 6 dígitos no e-mail (`/api/auth/forgot-password` e `/api/auth/reset-password`); **Treinos programados** integrados à Minha Rotina (`WorkoutPlan*`, `/api/workouts`); conclusão antecipada para **hábitos** (`confirmedScheduledDate` + selo verde `Concluída antecipadamente`); botões `+50 ml`, `+100 ml`, `+250 ml` e `+500 ml` na hidratação da Minha Rotina; recorrência e janela de tempo em **Tarefas**.
- **Redesign visual aprovado por Gustavo em prévia:** **Metas** (questionário em 4 passos + resumo ao vivo), **Progresso** (4 KPIs, gráfico vertical diário, barras por categoria e cards de metas), **Exercícios** (dashboard vivo com treinos programados) e **Insights** (Opção B em 4 abas: *Resumo · Dificuldades e Motivos · Heatmap · Humor e Energia*, **preservando o Heatmap atual intacto**).
- **Validação:** `.\mvnw.cmd -o test` com `70` executados, `69` aprovados, `0` falhas, `0` erros e `1` ignorado exclusivo de PostgreSQL; `V13` e `V14` aplicadas no PostgreSQL 17.9 local; rotas `/`, `/api/workouts`, `/api/insights`, `/api/insights/heatmap`, `/api/journal/checkins` verificadas na porta `8080`.

### KR-019.1 — Minha Rotina

- Definida por Gustavo como nova prioridade imediata para uso pessoal local, preservando integralmente as alterações locais não publicadas da `KR-017.1/2/3` na branch `feat/kr0171-insights` (baseada em `198d0bc` / `V11`).
- Módulo **Minha rotina** posicionado no topo do menu lateral (acima de **Visão geral**) e configurado como tela inicial após o login, mantendo o calendário completo em **Visão geral** e reproduzindo fielmente a referência visual aprovada ([Design System](DESIGN_SYSTEM.md#módulo-minha-rotina-kr-0191)).
- Migração aditiva `V12__routine_categories_observations_and_exclusions.sql` adicionando `category` e `observation` opcionais em `task`, `observation` e `deleted` (`DEFAULT FALSE`) em `habit_occurrence`, preservando `V1`–`V11` e todos os registros anteriores.
- Cadastro unificado reutilizando tarefas para atividades únicas e hábitos para recorrentes (horário fixo sem duração obrigatória ou intervalo com cálculo de duração, categorias variadas e acessibilidade preservada para atividades sem horário), cartões compactos de **Progresso do dia** e **Hidratação** (`+100 ml` e `+250 ml`), estados rápidos reversíveis (`✓` e `✕` com motivo/observação opcionais), menu contextual de três pontos (observação, edição com escopos existentes e exclusão individual ou desta e das próximas sem reaparecer após recarregar/reiniciar e preservando histórico) e integração de conclusões ao módulo **Progresso por categoria** sem duplicidade.
- Validação concluída com `14/14` testes JavaScript, `67` aprovados em H2 (`1` exclusivo de PostgreSQL), `68/68` aprovados em PostgreSQL 17.9 descartável, verificação de persistência após reinício completo do PostgreSQL e validação E2E no Chrome Headless em `1440`, `390` e `320 px` com prévia ativa em `127.0.0.1:18191`. [Evidências](HANDOFF.md#kr-0191--minha-rotina)

### KR-017.3 — Sugestões personalizadas em Insights

- Gustavo aprovou a KR-017.2. Até três sugestões por período, geradas por regras Java locais a partir dos indicadores. Sem sugestões quando os dados são insuficientes e sem diagnósticos, alterações automáticas ou APIs externas. Revisão ampla de UX/UI registrada como próxima prioridade após a KR-017. [Evidências](HANDOFF.md#kr-0173--sugestões-personalizadas-em-insights)

### KR-017.2 — Análise de dificuldades e padrões em Insights

- Gustavo aprovou a KR-017.1 funcional e visualmente, confirmou a exclusividade de escrita e autorizou a KR-017.2 na mesma branch, preservando as alterações locais.
- `GET /api/insights` passou a devolver motivos de não realização, atividades sem motivo, ranking de dificuldades e desempenho por dia da semana, para os filtros de 7, 30 e 90 dias. Os motivos vêm do histórico de estados existente (sem migração). Pendentes, cancelados e futuros ficam fora das taxas. Amostras pequenas são sinalizadas sem conclusão comportamental. [Evidências](HANDOFF.md#kr-0172--análise-de-dificuldades-e-padrões-em-insights)

### KR-016.6 — Conclusão antecipada e pontualidade de tarefas

- Confirmação explícita para tarefas de datas futuras, registro do instante real e pontualidade derivada do intervalo programado. A reabertura limpa a conclusão atual e mantém o histórico. Gustavo aprovou a prévia isolada. [Evidências](HANDOFF.md#kr-0166--conclusão-antecipada-e-pontualidade-de-tarefas)

### KR-018 — Estabilização e acesso pessoal

- Prioridade imediata com suspensão de novas funcionalidades para disponibilizar versão estável de uso diário local, preservando integralmente as alterações locais, migrações (`V8`, `V9`) e evidências da `KR-016.5A/B/C` na branch `feat/kr0165-habit-scheduling`.
- Migração aditiva `V10__email_registration_and_verification.sql`, tela inicial responsiva com opções de login, cadastro e confirmação de código, cadastro por e-mail único e senha com confirmação por código de 6 dígitos (BCrypt custo 12, validade de 10 minutos, uso único, limite de 5 tentativas e cooldown de 60 segundos no reenvio, sem ativar contas não verificadas), login por e-mail preservando contas legadas e seus registros, configuração SMTP externa fora do Git (`private/mail.properties` e suporte DPAPI no `kairos.cmd` reutilizando `data\kairos-local\kairos.cmd`).
- Validação concluída com `11/11` testes Node, `53` aprovados em H2 (`1` ignorado exclusivo de PostgreSQL), `54/54` aprovados em PostgreSQL 17.9 descartável, ensaio real de migração `V7 -> V8 -> V9 -> V10` com persistência e isolamento após encerramento e reinício do JAR e verificação E2E no Chrome headless em `1440`, `390` e `320 px`. [Evidências](HANDOFF.md#kr-018--estabilização-e-acesso-pessoal)

### Finalização da KR-012

- Gustavo confirmou a aceitação funcional inicial. Backup frio recuperado em uma instância isolada antes da aplicação da V4 no banco pessoal. Página, JavaScript e endpoints verificados na porta 8080. [Evidências e continuidade](HANDOFF.md)

### KR-012.2 — Sequências e anotações

- Sequência atual e recorde no histórico de hábitos, metas quantitativas e hidratação. Anotações de dificuldades vinculadas a ocorrências ou períodos válidos, com inclusão, consulta, edição e exclusão.
- 27 testes aprovados em cada banco de testes, H2 e PostgreSQL 17.9 descartável. V4 validada em banco isolado, JAR gerado e prévia fictícia verificada por HTTP. [Evidências e continuidade](HANDOFF.md)
- Gustavo sinalizou a complexidade dos indicadores. O ponto foi registrado para revisão na KR-013.

### KR-012.1 — Dashboard, histórico e indicadores

- Hoje consolidado e seção Progresso implementados usando os dados existentes por conta. O histórico de tarefas fica indisponível por falta de datas de conclusão.
- 26 testes aprovados em H2 e 26 em PostgreSQL 17.9 descartável, sem falhas, erros ou ignorados. JAR executável gerado com o POM original em pasta isolada. Prévia com dados fictícios verificada por HTTP. [Evidências e continuidade](HANDOFF.md)

### KR-011 — Metas, hidratação e exercícios

- Metas quantitativas com histórico por período, acompanhamento diário de água e exercícios com vínculo a metas compatíveis. A tela **Hoje** resume as três áreas.
- Suítes de H2 e PostgreSQL de testes com 24 aprovações cada. No PostgreSQL de uso pessoal, os logs confirmam aplicação da V3 e inicialização com validação dos mapeamentos do Hibernate.
- Acessibilidade da página inicial via HTTP 200 informada por Gustavo. Evidências e limites da verificação local em [HANDOFF.md](HANDOFF.md).

### KR-010 — Hábitos e rotinas recorrentes

- Retomada na branch `feat/kr010-habits-and-routines` a partir da KR-009 publicada na `main` (`17a4fbd`), aproveitando integralmente o backend inicial criado anteriormente e corrigindo regras de hábitos com início futuro e o contrato da frequência `DAILY` (`weekdays: []`).
- Implementação da migração Flyway aditiva `V2__habits_and_routines.sql` (`habit`, `habit_schedule`, `habit_occurrence`), módulo `br.com.kairos.habit`, relógio `America/Sao_Paulo` em `TimeConfig` e tratamento de conflito de integridade (`409`) em `ApiErrors`.
- Interface web responsiva com navegação **Hoje**, **Tarefas** e **Hábitos**, consulta de rotina em datas anteriores, estados pendente/realizado/não realizado, histórico individual (com correção de ocorrências passadas válidas, inclusive após arquivamento) e integração visual com tarefas pendentes, preservando a KR-009.
- Aceitação funcional inicial informada por Gustavo. Na consolidação final, `HabitService` foi ajustado para que alterações de recorrência, pausas e arquivamentos em hábitos já iniciados entrem em vigor no dia seguinte (`today + 1`), a retomada ative imediatamente quando o dia atual estava pausado e o avanço de `startDate` bloqueie datas posteriores a qualquer ocorrência programada ou realizada até hoje, preservando integralmente as ocorrências até o dia atual.
- Validação automatizada concluída com 16 testes (unitários, integração HTTP e regressão com dados fictícios) aprovados tanto em H2 (`mvnw verify`, com empacotamento do JAR em Java 21) quanto em PostgreSQL 17.9 descartável (`mvnw test`), sem falhas, erros ou ignorados.
- Feedback de produto e UX de Gustavo registrado no planejamento da **KR-013** (tema escuro com fundo preto, superfícies em tons escuros e roxos, identidade moderna e melhoria significativa da organização das informações e da experiência do usuário), sem implementação do redesign nesta etapa.
- Desenvolvimento assistido por agentes de IA, com direção de requisitos, regras de negócio e aceitação funcional por Gustavo Amaral.

### KR-009.1 — MVP web para uso pessoal

- Gustavo autorizou o novo modelo de entrega. Ele conduz requisitos, arquitetura colaborativa, gestão dos agentes e validação. Agentes executam a maior parte da implementação e dos testes autorizados.
- A implementação inclui provisionamento de contas pelo terminal, login e logout com sessão, CSRF, controle de tentativas, tarefas persistentes e interface web de mesma origem.
- A arquitetura e a origem dos padrões adaptados estão em [ARCHITECTURE.md](../ARCHITECTURE.md). Os checkpoints e as verificações da sessão estão em [HANDOFF.md](HANDOFF.md).
- A validação técnica inicial compilou o JAR em Java 21 e aprovou 7 de 7 testes em H2 e 7 de 7 em PostgreSQL 17.9, com migração V1 aplicada. Chrome headless verificou o fluxo de tarefas em quatro larguras e a persistência após reiniciar o JAR.

### KR-009 — Consolidação após aceitação inicial

- Aceitação funcional inicial informada por Gustavo, responsável pelo produto. O registro refere-se ao MVP local da KR-009.1.
- A revisão consolidou os controles de sessão, CSRF, isolamento de tarefas e proteção de configurações e dados locais. As correções ficaram restritas ao formulário de login, à validação de entrada e às regras de exclusão do Git.
- Na revisão, Maven offline executou 7 testes com H2 e os mesmos 7 com PostgreSQL 17.9 descartável. As duas rodadas passaram sem falhas, erros ou testes ignorados. Flyway aplicou a V1, e a compilação e o empacotamento passaram com Java 21.
- Agentes implementaram, revisaram e testaram as alterações. Gustavo conduz visão, requisitos, regras de negócio, decisões arquiteturais em colaboração com IA e validação da entrega.

Os registros TK a seguir descrevem o projeto nas datas das atividades.

### TK-000 — Definição do projeto

Status: Concluída.

Entregas:

- Definição dos objetivos do produto.
- Definição das funcionalidades planejadas.
- Planejamento das 12 fases de desenvolvimento.
- Definição da metodologia de aprendizado.
- Estratégia de portfólio público.
- Estratégia de privacidade.
- Diretrizes para utilização de agentes.
- Estratégia de documentação viva.
- Configuração das instruções personalizadas do projeto ChatGPT.

### TK-001 — Criação do projeto Java

Status: Concluída.

Entregas:

- Criação do projeto no IntelliJ IDEA.
- Configuração do Java 21 LTS.
- Utilização do build system IntelliJ.
- Criação da estrutura inicial.
- Projeto sem código de exemplo.
- Projeto sem frameworks ou dependências externas.

### TK-002 — Git, GitHub e documentação inicial

Status: Concluída.

Checklist:

- [x] Verificar instalação do Git.
- [x] Inicializar repositório local.
- [x] Verificar situação do repositório.
- [x] Renomear branch principal para main.
- [x] Revisar e atualizar .gitignore.
- [x] Verificar arquivos disponíveis para versionamento.
- [x] Criar pasta docs.
- [x] Criar README.md.
- [x] Criar PRODUCT.md.
- [x] Criar ROADMAP.md.
- [x] Criar e confirmar PROJECT_STATUS.md.
- [x] Criar AGENTS.md.
- [x] Criar SECURITY.md.
- [x] Criar CHANGELOG.md.
- [x] Criar LEARNING_LOG.md.
- [x] Verificar presença de conteúdo nos documentos.
- [x] Verificar situação da Staging Area.
- [x] Investigar problema de exibição de caracteres no terminal.
- [x] Confirmar leitura UTF-8 do PROJECT_STATUS.md.
- [x] Revisar os documentos recebidos e preparar correções REV-001 a REV-006 em cópias isoladas.
- [x] Confirmar a aplicação das correções no repositório local e sincronizar a documentação inicial.
- [x] Adicionar documentos selecionados às fontes do projeto ChatGPT.
- [x] Revisar arquivos antes da publicação.
- [x] Definir estratégia inicial de licenciamento.
- [x] Atualizar Staging Area.
- [x] Conferir conteúdo preparado para o commit.
- [x] Realizar primeiro commit (`99fee7a`).
- [x] Criar repositório público no GitHub.
- [x] Configurar repositório remoto (`origin`).
- [x] Realizar primeiro push e vincular `main` a `origin/main`.
- [x] Verificar publicação no GitHub.
- [x] Concluir avaliação de aprendizado da atividade.
- [x] Publicar no GitHub a consolidação documental final da TK-002 (`7703685` em `origin/main`) e sincronizar as fontes do projeto ChatGPT.

### TK-003 — Primeiro programa Java

Status: Concluída (`d83de75` em `origin/main`).

Checklist:

- [x] Diagnosticar e remover bloqueio residual `.git/index.lock` após investigação de processos Git, sem perda de alterações.
- [x] Criar o pacote inicial `br.com.tikado` em `src/` (posteriormente migrado para `br.com.kairos` na `TK-008`).
- [x] Implementar a classe `Main.java` com o método `main`.
- [x] Compilar e executar o programa exibindo duas mensagens de boas-vindas no console.
- [x] Realizar teste intencional de erro de sintaxe (remoção de pontos e vírgulas), diagnosticar, corrigir e retestar.
- [x] Concluir avaliação conceitual e prática de aprendizado da atividade.
- [x] Preparar `src/br/com/tikado/Main.java` na Staging Area.
- [x] Consolidar a documentação da TK-003 no diretório de trabalho.
- [x] Atualizar Staging Area com a documentação consolidada, realizar commit (`d83de75`) e publicar no GitHub (`git push`).

### TK-007 — Menu interativo e estrutura inicial de tarefas

Status: Em andamento — atividade a ser retomada (alterações locais e pendências técnicas preservadas integralmente durante a `TK-008`).

Progresso atual preservado no código-fonte:

- Criação da classe de modelo `br.com.kairos.model.Tarefa` com atributos (`nome`, `horario`, `duracaoMinutos`, `concluida`), construtor, getters, setters e métodos `concluir()` e `reabrir()`.
- Criação da classe de serviço `br.com.kairos.service.GerenciadorTarefas` com armazenamento em memória (`ArrayList<Tarefa>`) e operações `adicionarTarefa`, `quantidadeTarefas` e `listarTarefas`.
- Evolução de `br.com.kairos.Main` com `Scanner`, exibição de menu (`exibirMenu()`) e estrutura `switch` inicial para cadastro, listagem, consulta de quantidade e encerramento.

Pendências técnicas para retomada:

- Tratar a quebra de linha residual no buffer do `Scanner` após `sc.nextInt()` antes da leitura com `sc.nextLine()` no cadastro de tarefas.
- Exibir no console o valor retornado por `gerenciador.quantidadeTarefas()` na opção `3`.
- Implementar o laço de repetição contínuo do menu e as validações básicas de entrada.

### TK-008 — Renomeação integral do projeto TIKADO para KAIROS

Status: Em consolidação final (migração local, diretório raiz, IDE e repositório remoto concluídos; pendentes revisão final, sincronização das fontes do ChatGPT, commit e push).

Entregas realizadas:

- [x] Verificação do estado inicial do Git (`main` alinhada a `origin/main` em `d83de75`) e preservação integral das alterações não commitadas da `TK-007`.
- [x] Mapeamento completo das referências a `TIKADO`, `Tikado` e `tikado` no código, configurações e documentação.
- [x] Migração dos pacotes e diretórios Java de `br.com.tikado` para `br.com.kairos` (`Main.java`, `model/Tarefa.java` e `service/GerenciadorTarefas.java`), atualizando `package` e `import`.
- [x] Atualização das mensagens de console em `Main.java` para a identidade `KAIROS` e o slogan `"Faça o tempo ter propósito."`, sem alterar regras de negócio ou lógica da `TK-007`.
- [x] Renomeação do arquivo de módulo local do IntelliJ (`tikado.iml` -> `kairos.iml`) e atualização da referência em `.idea/modules.xml`.
- [x] Atualização integral dos oito documentos Markdown do projeto, preservando identificadores históricos `TK-000` a `TK-008` e adotando o prefixo `KR` para atividades futuras.
- [x] Validação de compilação, execução com dados fictícios, codificação UTF-8 sem BOM, links internos e integridade do Git (`git diff --check` e `git status`).
- [x] Renomeação do repositório público no GitHub para `gustavoamaralv/kairos` (preservando visibilidade pública e os três commits existentes) e atualização da URL do remoto `origin` para `https://github.com/gustavoamaralv/kairos.git`.
- [x] Renomeação do diretório raiz local para `kairos/`, reabertura no IntelliJ IDEA com reconhecimento correto dos pacotes, compilação/execução bem-sucedidas (incluindo a opção `0`) e verificação de `git status` sem conflitos.
- [ ] Revisão final das alterações da `TK-008`.
- [ ] Sincronização das fontes atualizadas no projeto ChatGPT.
- [ ] Realização de commit e push no GitHub.

## 4. Estrutura ao final da TK-008

```text
kairos/
├── .git/
├── .idea/
├── docs/
│   ├── LEARNING_LOG.md
│   ├── PRODUCT.md
│   ├── PROJECT_STATUS.md
│   └── ROADMAP.md
├── src/
│   └── br/
│       └── com/
│           └── kairos/
│               ├── model/
│               │   └── Tarefa.java
│               ├── service/
│               │   └── GerenciadorTarefas.java
│               └── Main.java
├── .gitignore
├── AGENTS.md
├── CHANGELOG.md
├── README.md
├── SECURITY.md
└── kairos.iml
```

Os arquivos de configuração local do IntelliJ (`.idea/` e `*.iml`) e os artefatos de compilação (`out/`, `*.class`) estão excluídos do versionamento.

A pasta `src/` contém o pacote base `br.com.kairos` com o ponto de entrada `Main.java` e os subpacotes `br.com.kairos.model` (`Tarefa.java`) e `br.com.kairos.service` (`GerenciadorTarefas.java`), referentes à atividade `TK-007` em andamento.

## 5. Funcionalidades do protótipo de console

O projeto dispõe de uma aplicação inicial executável em console (`br.com.kairos.Main`), em desenvolvimento na `TK-007`, contendo:

- Exibição de boas-vindas (`"Bem-vindo ao KAIROS!"`) e slogan principal (`"Faça o tempo ter propósito."`).
- Menu inicial em console (`1 - Cadastrar tarefa`, `2 - Listar tarefas`, `3 - Quantidade de tarefas`, `0 - Sair`) com leitura via `Scanner` e estrutura `switch` de execução única (ainda sem laço de repetição contínuo).
- Classes iniciais em memória `Tarefa` e `GerenciadorTarefas` (`ArrayList<Tarefa>`).

Observação sobre a `TK-007` em andamento (preservada sem alteração de lógica na `TK-008`): no estado atual do código autoral em progresso, a leitura de `sc.nextInt()` da opção do menu seguida imediatamente de `sc.nextLine()` no cadastro consome a quebra de linha pendente, e a opção `3` invoca `gerenciador.quantidadeTarefas()` sem imprimir o retorno no console — pontos naturais a serem tratados pelo desenvolvedor na retomada da `TK-007`.

Ainda não há persistência permanente de dados, autenticação ou versão oficialmente lançada.

## 6. Decisões técnicas

| ID | Decisão |
|---|---|
| DT-001 | Utilizar Java 21 LTS. |
| DT-002 | Iniciar com Java puro, sem frameworks. |
| DT-003 | Utilizar o build system IntelliJ inicialmente. |
| DT-004 | Adotar main como branch principal. |
| DT-005 | Manter o código principal em repositório público. |
| DT-006 | Manter dados pessoais reais fora dos repositórios Git. |
| DT-007 | Ignorar configurações locais da IDE. |
| DT-008 | Manter documentação atualizada continuamente. |
| DT-009 | Utilizar agentes de IA seletivamente. |
| DT-010 | Adotar desenvolvimento incremental orientado ao aprendizado. |
| DT-011 | Manter repositório público com direitos autorais reservados, sem licença de código aberto inicialmente. |
| DT-012 | Adotar inicialmente `br.com.tikado` como pacote raiz da aplicação Java (substituída pela `DT-015` na `TK-008`). |
| DT-013 | Adotar `KAIROS` como nome provisório do produto em substituição a `TIKADO`, preservando o histórico Git e registros anteriores para rastreabilidade (`TK-008`). |
| DT-014 | Adotar `"Faça o tempo ter propósito."` como slogan principal do produto (`TK-008`). |
| DT-015 | Migrar o pacote raiz Java de `br.com.tikado` para `br.com.kairos` e seus subpacotes (`TK-008`). |
| DT-016 | Preservar os identificadores históricos `TK-000` a `TK-008` e adotar o prefixo `KR` para todas as atividades futuras (`TK-008`). |
| DT-017 | Priorizar o MVP web local em Java 21 e monólito modular, com agentes responsáveis predominantemente pela implementação autorizada (KR-009.1). |
| DT-018 | Usar PostgreSQL dedicado com Flyway, sessão de servidor e provisionamento de contas pelo terminal (KR-009.1). |
| DT-019 | Modelar recorrência de hábitos como linha do tempo (`habit_schedule`), persistindo apenas ocorrências realizadas (`habit_occurrence`) com restrição única e fuso padrão `America/Sao_Paulo`, e padronizar `DAILY` com `weekdays: []` (KR-010). |

## 7. Segurança e privacidade no protótipo de console

Medidas iniciais:

- Configuração do .gitignore.
- Exclusão de possíveis arquivos de credenciais.
- Exclusão de pastas destinadas a dados pessoais.
- Exclusão de arquivos de bancos de dados locais.
- Criação do SECURITY.md.
- Definição de limites para atuação dos agentes de IA.
- Separação planejada entre código público e dados privados.
- Separação entre registros públicos de aprendizado e avaliações pessoais detalhadas.
- Planejamento de revisão antes da publicação.

A estratégia de segurança ainda é preliminar e não representa uma auditoria completa.

## 8. Testes e qualidade

### Aplicação de console

- Aplicação executável: aplicação inicial em console (`br.com.kairos.Main`), com modelo `Tarefa` e serviço em memória `GerenciadorTarefas` (`TK-007` em andamento).
- Testes manuais realizados (TK-003): compilação e execução da classe `Main` original confirmadas pelo desenvolvedor e publicadas no commit `d83de75`.
- Testes de migração e validação realizados (TK-008): compilação integral com `javac -encoding UTF-8` dos três arquivos em `br.com.kairos` sem erros ou avisos; execução em console de `br.com.kairos.Main` com entradas fictícias validando os fluxos existentes do menu (`0 - Sair`, `1 - Cadastrar tarefa`, `2 - Listar tarefas`, `3 - Quantidade de tarefas` e opção inválida) e confirmando a exibição das novas mensagens do `KAIROS` e do slogan `"Faça o tempo ter propósito."`, sem regressão sobre o estado em andamento da `TK-007`.
- Testes unitários: ainda inexistentes.
- Testes automatizados: ainda inexistentes.
- Build da aplicação: compilação Java 21 verificada sem erros.
- Code review de implementação: inspeção do arquivo `src/br/com/tikado/Main.java` na `TK-003` (`d83de75`) e verificação pós-migração dos pacotes `br.com.kairos`, `br.com.kairos.model` e `br.com.kairos.service` na `TK-008`, confirmando declarações de pacotes, imports, legibilidade e codificação UTF-8 sem BOM.
- Agentes técnicos utilizados seletivamente para revisão, preparação das correções REV-001 a REV-006, consolidações documentais e execução da migração estrutural de identidade `TK-008`. As implementações de código da aplicação (`TK-003` e `TK-007` em andamento) são de autoria do desenvolvedor.

### Verificações realizadas

- Instalação do Git.
- Inicialização do repositório local.
- Configuração da branch principal.
- Presença dos oito documentos iniciais.
- Presença de conteúdo nos documentos.
- Situação dos arquivos na Staging Area.
- Leitura UTF-8 do PROJECT_STATUS.md.

### Revisão documental (REV-001 a REV-006)

- REV-001: ajuste preparado no .gitignore para limitar data e private à raiz.
- REV-002: licenciamento permanece pendente; nenhum arquivo LICENSE foi criado.
- REV-003: restrições de segurança da fase 07 registradas no roadmap, em conformidade com as diretrizes do SECURITY.md.
- REV-004: conceitos e comandos efetivamente apresentados ao desenvolvedor registrados no LEARNING_LOG.md, sem atribuição de domínio.
- REV-005: progresso, verificações e pendências registrados neste documento.
- REV-006: links relativos para os sete documentos adicionados ao README.md.
- CHANGELOG.md atualizado na seção Unreleased.

Verificações nas cópias isoladas: leitura UTF-8 dos dez arquivos recebidos, resolução dos sete links do README, teste das regras do .gitignore com caminhos fictícios, revisão das diferenças por Git e inspeção de possíveis credenciais e informações sensíveis no conteúdo disponível. Nenhuma credencial evidente foi identificada. Os resultados não substituem a verificação do repositório local nem uma auditoria de segurança.

### Consolidação documental e revisão pré-publicação

Resultados verificados diretamente no repositório local:

- Confirmação da aplicação sem erros do patch REV-001 a REV-006 na área de trabalho (`git status` e `git diff --stat` conferidos antes desta consolidação com oito documentos rastreados, 1.468 linhas adicionadas e `.gitignore` atualizado como não rastreado).
- Registro da decisão `DT-011` em `README.md`, `docs/PRODUCT.md`, `docs/PROJECT_STATUS.md` e `CHANGELOG.md`, mantendo intencionalmente a ausência do arquivo `LICENSE`.
- Validação estrita de codificação UTF-8 (sem BOM e com quebras de linha CRLF padronizadas) nos nove arquivos destinados à publicação (`.gitignore`, `AGENTS.md`, `CHANGELOG.md`, `README.md`, `SECURITY.md`, `docs/LEARNING_LOG.md`, `docs/PRODUCT.md`, `docs/PROJECT_STATUS.md` e `docs/ROADMAP.md`).
- Resolução confirmada dos sete links relativos de documentação presentes no `README.md`.
- Verificação das regras do `.gitignore` com `git status --ignored` e `git check-ignore`, confirmando a exclusão de `.idea/`, `tikado.iml`, `.env`, `.env.*` (exceto `.env.example`), `secrets/`, bancos locais (`*.db`, `*.sqlite`, `*.sqlite3`) e diretórios `/data/` e `/private/` apenas na raiz.
- Inspeção preventiva dos nove arquivos destinados à publicação quanto a credenciais, tokens, chaves, caminhos locais absolutos, endereços privados e dados pessoais sensíveis, sem ocorrências indevidas identificadas.

Informação relatada pelo desenvolvedor:

- Adição dos nove arquivos do projeto às fontes do projeto no ChatGPT (recomenda-se atualizar nas fontes os quatro documentos modificados nesta consolidação da `DT-011`).

### Publicação inicial e consolidação final da TK-002

Resultados verificados diretamente no repositório local e terminal:

- Primeiro commit registrado na branch `main` sob o hash `99fee7a` (`chore: initialize project structure and documentation`), contendo os nove arquivos previstos (`.gitignore` e oito documentos Markdown, totalizando 1.522 inserções).
- Repositório remoto `origin` configurado para `https://github.com/gustavoamaralv/tikado.git`, com a branch local `main` vinculada ao upstream `origin/main` e árvore de trabalho limpa antes desta consolidação final.
- Versão exata do JDK confirmada no terminal via `java -version` e `javac -version` (`Eclipse Temurin 21.0.13.1`, build `21.0.13.1+2-LTS`) e corrigida na tabela de ambiente deste documento.
- Conferência de consistência documental, codificação UTF-8 sem BOM, `git status`, `git diff --stat` e `git diff --check` nos arquivos modificados nesta etapa final.

Informações confirmadas pelo desenvolvedor:

- Verificação visual da publicação do repositório público no GitHub (`https://github.com/gustavoamaralv/tikado`).
- Conclusão e aprovação da avaliação de aprendizado referente à `TK-002`.
- Publicação da consolidação documental final da `TK-002` no commit `7703685` (`docs: update project docs and mark transition to TK-003`) em `origin/main` e sincronização das fontes do projeto ChatGPT, encerrando formalmente a `TK-002`.

### Implementação inicial e consolidação documental da TK-003

Resultados verificados diretamente no repositório local e terminal:

- Confirmado o encerramento da `TK-002` no histórico Git com o commit `7703685` alinhado a `origin/main`.
- Ausência de bloqueios ativos em `.git/` e árvore íntegra após a remoção prévia de um arquivo residual `.git/index.lock` (investigado quanto a processos Git ativos, sem perda de alterações; origem exata desconhecida).
- Presença de `src/br/com/tikado/Main.java` preparado na Staging Area (`new file`), preservado sem modificações.
- Compilação e execução isoladas verificadas com `javac -encoding UTF-8` e `java` (JDK 21.0.13.1), com código de saída `0` e emissão das duas linhas de boas-vindas definidas pelo desenvolvedor.
- Validação de consistência documental, codificação UTF-8 sem BOM com quebras CRLF, `git status`, `git diff --check` e `git diff --cached --check`, confirmando que somente `src/br/com/tikado/Main.java` permanece preparado na Staging Area.

Informações confirmadas pelo desenvolvedor:

- Criação autoral do pacote `br.com.tikado` e da classe `Main.java`, seguida de compilação e execução bem-sucedidas.
- Realização de teste intencional de erro de sintaxe pela remoção de pontos e vírgulas, diagnóstico da mensagem do compilador, correção do código e reteste com sucesso.
- Conclusão e aprovação na avaliação conceitual e prática da `TK-003`, seguida da publicação do commit `d83de75` (`feat: add initial Main class and update project documentation`) em `origin/main`.

### Migração de identidade TIKADO para KAIROS (TK-008)

Resultados verificados diretamente no repositório local e terminal:

- Estado inicial do Git verificado antes da migração: branch `main` alinhada a `origin/main` no commit `d83de75`, com alterações locais não commitadas da `TK-007` em `Main.java`, `model/Tarefa.java` e `service/GerenciadorTarefas.java`.
- Renomeação estrutural concluída de `src/br/com/tikado/` para `src/br/com/kairos/` (incluindo `model/` e `service/`), remoção dos diretórios antigos vazios, limpeza de `out/production/tikado` e renomeação de `tikado.iml` para `kairos.iml` com atualização em `.idea/modules.xml`.
- Compilação Java 21 (`javac -encoding UTF-8`) e testes funcionais em console com dados fictícios executados com sucesso em `br.com.kairos.Main`.
- Verificação de links internos, codificação UTF-8 sem BOM, `git diff --check`, `git status`, URL remota `origin` (`https://github.com/gustavoamaralv/kairos.git`) e varredura de referências residuais a `tikado` (preservadas apenas em registros históricos).

Informações confirmadas pelo desenvolvedor:

- Repositório no GitHub renomeado para `gustavoamaralv/kairos`, mantendo visibilidade pública e histórico dos três commits (`99fee7a`, `7703685` e `d83de75`).
- Remoto `origin` atualizado para `https://github.com/gustavoamaralv/kairos.git` e diretório local renomeado para `kairos/`.
- Projeto reaberto no IntelliJ IDEA com estrutura de pacotes reconhecida corretamente, compilação e execução da aplicação bem-sucedidas (incluindo a opção `0`) e `git status` apresentando os arquivos esperados sem conflitos.

## 9. Controle de versões

### Estado atual (`main` — `e2780ef`)

| Item | Situação |
|---|---|
| Repositório local / remoto | `https://github.com/gustavoamaralv/kairos.git` (público) |
| Branch principal | `main` alinhada a `origin/main` no commit **`e2780ef`** |
| Últimas entregas na `main` | `e2780ef` (`KR-017` + `KR-020`, `V13`–`V14`), `4d592b5` (`KR-019.1`, `V12`), `198d0bc` (`KR-016.6`, `V11`), `0d7bb8d` (`KR-016.5` + `KR-018`, `V8`–`V10`) |
| Esquema Flyway | `V1` a `V14` aplicadas no PostgreSQL 17.9 local (`127.0.0.1:54329`) |
| Testes automatizados | `70` executados (`69` aprovados, `0` falhas, `0` erros, `1` ignorado exclusivo de PostgreSQL) |

### Registro histórico da TK-008 (preservado para rastreabilidade)

| Item | Situação |
|---|---|
| Repositório local | Inicializado |
| Branch principal | main (vinculada e alinhada a origin/main no commit `d83de75`) |
| Commits realizados | 3 (`99fee7a`, `7703685` e `d83de75` publicados em `origin/main`) |
| Repositório remoto | Configurado (`https://github.com/gustavoamaralv/kairos.git`, visibilidade pública e 3 commits preservados) |
| Publicação no GitHub | `TK-003` publicada (`d83de75`); alterações da `TK-008` e da `TK-007` (em andamento) locais, aguardando revisão final, commit e push |
| Árvore de trabalho / Staging Area | Renomeação `Main.java` rastreada no índice e classes `Tarefa.java` / `GerenciadorTarefas.java` + 8 documentos Markdown modificados localmente em `br.com.kairos` |
| Versão oficialmente lançada | Nenhuma |

### Histórico da Staging Area e publicação inicial

Durante a preparação inicial, `git status` e `git diff --cached --stat` identificaram que os oito documentos haviam sido adicionados vazios à Staging Area e que o `.gitignore` ainda não era rastreado.

Após a aplicação do patch REV-001 a REV-006 e da revisão pré-publicação (DT-011), a Staging Area foi atualizada integralmente e o primeiro commit (`99fee7a`) registrou os nove arquivos com 1.522 inserções, seguido do primeiro `push` com vinculação da branch `main` a `origin/main`. A consolidação documental final da `TK-002` foi registrada e publicada no commit `7703685` (`docs: update project docs and mark transition to TK-003`).

Antes da preparação da `TK-003`, foi identificado um bloqueio residual `.git/index.lock` de origem exata desconhecida; após investigação para confirmar a ausência de processos Git em execução, o arquivo de bloqueio foi removido sem indícios de corrupção ou perda de alterações.

No encerramento da `TK-003`, o commit `d83de75` publicou `src/br/com/tikado/Main.java` e a documentação consolidada em `origin/main`. Posteriormente, durante a `TK-007`, o desenvolvedor iniciou localmente `Tarefa.java`, `GerenciadorTarefas.java` e o menu em `Main.java`. Na `TK-008`, toda a estrutura e documentação foram migradas para `KAIROS` (`br.com.kairos`), mantendo as alterações da `TK-007` intactas e sem realizar commit ou push automáticos.

### Codificação de caracteres

Foi identificada uma exibição incorreta de caracteres acentuados durante a leitura do PROJECT_STATUS.md pelo PowerShell.

A leitura correta foi confirmada utilizando:

```powershell
Get-Content docs/PROJECT_STATUS.md -Encoding UTF8
```

Não foi necessário modificar a codificação desse arquivo.

## 10. Riscos e pendências registrados na TK-008

| Item | Situação |
|---|---|
| Licença do projeto | Definida inicialmente (DT-011: direitos autorais reservados, sem licença aberta); reavaliação comercial futura pendente |
| Repositório remoto e diretório raiz | Concluídos: repositório público renomeado para `gustavoamaralv/kairos`, `origin` atualizado para `https://github.com/gustavoamaralv/kairos.git`, diretório local renomeado para `kairos/` e projeto validado no IntelliJ IDEA |
| Primeiro commit e encerramento da TK-002 e TK-003 | Concluídos (`99fee7a`, `7703685` e `d83de75` em `origin/main`) |
| Bloqueio residual `.git/index.lock` | Resolvido na `TK-003` sem perda de alterações |
| Renomeação integral para KAIROS (TK-008) | Em consolidação final: migração técnica, diretório local, IDE e repositório GitHub concluídos; pendentes revisão final, sincronização das fontes do ChatGPT, commit e push (definindo a separação em relação aos arquivos em andamento da `TK-007`) |
| Retomada da TK-007 (menu interativo) | Atividade a ser retomada em `br.com.kairos` após o fechamento da `TK-008`; pendências técnicas mantidas: limpeza de buffer `Scanner` após `nextInt()`, exibição do retorno na opção `3`, laço de repetição do menu e validações |
| Fontes do projeto ChatGPT | Pendentes de sincronização com a documentação consolidada da `TK-008` |
| Criação e revisão da documentação inicial | Concluídas |
| Avaliação de aprendizado da TK-002 | Concluída e aprovada |
| Avaliação conceitual e prática da TK-003 | Concluída e aprovada (confirmado pelo desenvolvedor) |
| Seção Estado atual do `SECURITY.md` | Atualizada na `TK-008` para refletir a identidade `KAIROS` (`br.com.kairos.Main`) e a estrutura inicial em memória sem autenticação, persistência ou serviços externos |
| Armazenamento privado | Planejado |
| Segurança da aplicação | Ainda não implementada |
| MVP comercial | Ainda não definido |

## 11. Próxima atividade

1. **Ajustes finos pós-teste de Gustavo (`KR-020.x`):** corrigir os pontos que Gustavo listar após testar as novas telas (`V14`) no dia a dia em `http://127.0.0.1:8080`.
2. **Validação complementar:** rodar a suíte completa em PostgreSQL 17.9 descartável (incluindo `vinculoAguardaEdicaoEmTransacaoPostgres`), testar `POST /api/auth/forgot-password` e `reset-password` com SMTP real e conferir responsividade mobile (`390` e `320 px`) nas telas redesenhadas.
3. **Melhorias opcionais identificadas:**
   - Editar treinos programados (`PUT /api/workouts/{id}`) em vez de apenas criar/remover.
   - Persistir recorrência nativa em tarefas (atualmente tarefas recorrentes reutilizam hábitos para aparecerem na Minha Rotina).
   - Remover aviso de deprecation em `InsightSuggestions.java` (`new Locale("pt", "BR")` -> `Locale.of("pt", "BR")`).
   - A `KR-015` (hospedagem) segue suspensa.

## 12. Manutenção deste documento

Atualizar este documento sempre que houver:

- Conclusão de atividades.
- Alterações relevantes na estrutura.
- Novas decisões técnicas.
- Implementação de funcionalidades.
- Resultados de testes.
- Identificação de riscos.
- Alterações no ambiente.
- Novas pendências.
- Alterações relevantes no controle de versões.
- Mudança da próxima atividade.

Registrar apenas resultados confirmados. Não apresentar funcionalidades planejadas como implementadas.

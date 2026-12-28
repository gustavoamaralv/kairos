# KAIROS — Changelog

Este documento registra as alterações relevantes do projeto KAIROS (anteriormente denominado TIKADO).

## [Unreleased]

### KR-022 — Recorrência nativa em tarefas (`V16`) e precisão dos lembretes

- **Migração aditiva `V16__task_recurrence.sql`:** adiciona `recurrence_frequency` (`ONCE`, `DAILY`, `WEEKLY`), `recurrence_weekdays` e `recurrence_series_id` diretamente em `task`. Ao concluir (`DONE`) ou marcar como não realizada (`MISSED`) uma tarefa recorrente, o backend gera automaticamente a próxima ocorrência na próxima data válida da série sem duplicar.
- **Lembretes:** corrigido arredondamento para cima (`(seconds + 59) / 60`) no cálculo de minutos restantes em `ReminderService`, exibindo corretamente `5 min` quando faltam entre `4m01s` e `5m00s`.

### KR-021 — Módulo de Lembretes configuráveis e Notificações fora da aba (`V15`)

- **Migração aditiva `V15__reminders.sql` (`br.com.kairos.reminder`):** tabelas `activity_reminder` (antecedência configurável de `5`, `10` ou `60` minutos antes do horário programado para tarefas e hábitos, com chave única por titular e atividade) e `reminder_preferences` (`browser_notifications` e `sound_enabled`).
- **API `/api/reminders`:** dashboard com tarefas/hábitos elegíveis, `PUT /api/reminders`, `DELETE /api/reminders/{id}`, `PUT /api/reminders/preferences` e `GET /api/reminders/due` para disparo em tempo real apenas de atividades ainda `PENDING`.
- **Interface e notificações fora da aba:** novo item **Lembretes** no menu lateral, controle de permissão nativa do navegador (`Notification API` — exibe alertas do Windows mesmo com o usuário em outra aba como o YouTube), botão **"Testar lembrete agora"**, toast interativo no canto da tela e toque discreto sintetizado via Web Audio API.

### KR-020 — Evoluções de uso diário, Diário, Heatmaps, Recuperação de senha e Redesign UX (`V13` e `V14`)

- **Correções em Insights e Histórico:** atividades de hoje marcadas como `MISSED` antes do horário programado passam a constar imediatamente em **Insights**; tarefas sem data agendada marcadas como `DONE` ou `MISSED` entram nos indicadores pela data real; corrigida mensagem contraditória em *Motivos de não realização* quando não há motivo informado; proteção defensiva em `ActivityHistory` contra `NoSuchElementException`.
- **Migração aditiva `V13__daily_journal_and_reviews.sql` (`br.com.kairos.journal`):** novo módulo **Diário** com check-in rápido diário (humor 1–5, energia 1–5, nota, destaques e ajustes) e revisão semanal (vitórias, obstáculos e ajustes de metas), mais endpoints `/api/journal/checkins` e `/api/journal/reviews`.
- **Heatmap de consistência, Recordes, Categorias e Correlações:** novo endpoint `GET /api/insights/heatmap` (Mensal e Anual, preservado intacto no redesign), desempenho por categoria, painel de recordes do período e correlação automática com humor e energia em **Insights**.
- **Migração aditiva `V14__password_reset_and_workout_plans.sql`:**
  - **Recuperação de senha por código no e-mail:** `POST /api/auth/forgot-password` e `POST /api/auth/reset-password` (reaproveitando SMTP TLS, BCrypt, validade de 10 min, limite de 5 tentativas, cooldown de 60s e rate limit).
  - **Treinos programados integrados à Minha Rotina (`WorkoutPlan*`, `/api/workouts`):** cadastro com chips rápidos, toggle *"Mostrar na Minha Rotina"*, recorrência (`ONCE`/`DAILY`/`WEEKLY`), horário fixo ou intervalo (início e fim), KPIs semanais, botão *"Registrar hoje ✓"* e sincronização automática com metas vinculadas e agenda.
- **Conclusão antecipada para Hábitos e Tarefas:** `HabitController`/`RoutineService` passam a aceitar conclusão antecipada com confirmação (`confirmedScheduledDate`), mantendo a ocorrência visível na data programada com o selo **`Concluída antecipadamente`** e contabilizada em **Insights -> Antecipadas**.
- **Minha Rotina — Hidratação:** botões rápidos atualizados para `+50 ml`, `+100 ml`, `+250 ml` e `+500 ml`.
- **Tarefas:** suporte a recorrência (*Não repetir / Todos os dias / Dias específicos*) e janela de tempo (*Horário fixo / Início e fim*) no formulário de cadastro.
- **Redesign visual aprovado em prévia:** **Metas** (questionário guiado em 4 passos + resumo ao vivo), **Progresso** (4 KPIs, gráfico vertical de evolução diária, barras por categoria e cards de metas), **Exercícios** (dashboard vivo com treinos programados) e **Insights** (Opção B em 4 abas: *Resumo · Dificuldades e Motivos · Heatmap · Humor e Energia*, mantendo o Heatmap atual intacto).

- KR-019.1 posiciona Minha rotina acima da Visão geral como tela inicial após login (mantendo o calendário na Visão geral), reproduz o design aprovado com cartões compactos de Progresso do dia e Hidratação, lista cronológica em painel único com quadrados rápidos de conclusão e não realização reversíveis, cadastro unificado reutilizando tarefas e hábitos (horário fixo ou intervalo), menu contextual com observação, edição e exclusão (individual ou desta e das próximas em recorrentes, preservando histórico), estado vazio "Crie sua rotina" e migração aditiva V12 com categorias em tarefas integradas ao Progresso por categoria.
- KR-017.3 acrescenta a Insights até três sugestões por período, geradas por regras locais com base em motivos recorrentes, dificuldades, pontualidade e dia da semana. Sem dados suficientes, não há sugestões. Sem migração, dependência ou API externa.
- KR-017.2 acrescenta a Insights o gráfico de motivos de não realização, o indicador de atividades sem motivo, o ranking de tarefas e hábitos com maior dificuldade e o desempenho por dia da semana, com consulta às atividades de cada indicador e aviso de amostra pequena. Não há migração.
- KR-017.1 adiciona Insights ao menu lateral com filtros de 7, 30 e 90 dias, taxa de conclusão, atividades não realizadas, tarefas antecipadas e melhor sequência, com consulta às atividades de cada indicador.
- KR-016.6 exige confirmação para concluir tarefas de datas futuras. A V11 registra o instante da conclusão e permite exibir a pontualidade quando a programação está completa. A reabertura limpa a conclusão atual e mantém o histórico.

### KR-018 — Estabilização e acesso pessoal

- Migração aditiva `V10__email_registration_and_verification.sql` com ampliação de `kairos_user.username` para `VARCHAR(254)`, coluna `email` única (anulável para contas legadas), `email_verified` (`DEFAULT TRUE`) e controle transacional do código de confirmação.
- Tela inicial responsiva com opções de **Entrar** (por e-mail ou usuário legado), **Criar conta** e **Confirmar código**, cadastro com senha validada e hash BCrypt custo 12, código numérico de 6 dígitos com hash BCrypt, validade de 10 minutos, uso único, limite de 5 tentativas e intervalo mínimo de 60 segundos para reenvio, mantendo contas não verificadas inativas.
- Cliente SMTP TLS 1.2/1.3 nativo em JDK 21 sem novas dependências Maven, com configuração externa privada fora do Git (`private/mail.properties` e segredo protegido por DPAPI via `kairos.cmd`, reutilizando `data\kairos-local\kairos.cmd`).
- Suspensão temporária de novas funcionalidades para priorizar a operação diária local estável, preservando o roadmap e registrando as próximas evoluções de produto.

### KR-016.5 — Escopos de edição, arraste na agenda e histórico de reagendamentos

- Migração aditiva `V8__habit_scheduling_scopes.sql` com vigência temporal de horário/duração em `habit_schedule` e exceções individuais por `effective_date` em `habit_occurrence`, permitindo editar *Apenas esta ocorrência*, *Esta e as próximas* ou *Todas as ocorrências* sem perder estado ou histórico.
- Reagendamento visual por arrastar e soltar nas grades diária e semanal (com confirmação explícita, suporte a toque, alternativa manual por teclado e preservação da duração).
- Migração aditiva `V9__activity_schedule_history.sql` (`activity_schedule_change`) para histórico auditável de alterações de programação de tarefas, ocorrências e séries de hábitos com observação opcional de até 500 caracteres.

### KR-016.4 — Estados, motivos e histórico de atividades

- Migração aditiva `V7` com estados explícitos (`PENDING`, `DONE`, `MISSED`, `CANCELLED`) em tarefas e ocorrências de hábitos e tabela `activity_state_change` para histórico auditável de transições.
- Registro opcional de motivo estruturado (`MissedReason`) e observação (até 500 caracteres) ao marcar atividade como não realizada, com edição posterior registrada no histórico sem duplicar ocorrências nem alterar a recorrência do hábito.
- Menu contextual integrado às listas de tarefas e hábitos para concluir, marcar como não realizada, cancelar, reabrir e consultar o histórico individual em desktop e celular.
- Exclusão de atividades canceladas dos denominadores de indicadores e sequências, e contabilização imediata de ocorrências de hoje marcadas como realizadas ou não realizadas em `/api/progress` (mantendo fora do denominador apenas horários futuros ainda pendentes).

### KR-016.3 — Menu contextual de atividades

- O calendário diário, semanal e mensal abre os detalhes de tarefas e ocorrências de hábitos. A contagem do mês dá acesso às atividades da data na grade compacta.
- Tarefas podem ser concluídas, reabertas, editadas, reagendadas ou excluídas após confirmação. Concluir e reabrir um hábito afeta a data selecionada. A edição da recorrência abre o formulário de hábitos em um fluxo separado.

### KR-016.2B — Espaço da Visão Geral

- Calendário em largura integral com Hidratação e Progresso de hoje acima da grade. O módulo Tarefas mantém o acesso às tarefas sem hora ou data.

### KR-016.2A — Escala temporal do calendário

- Grades de dia e semana com subdivisões de 15 minutos, altura proporcional e colunas calculadas pelas sobreposições reais. Atividades breves têm cartões compactos ou marcas no horário exato, com acesso em botões maiores quando necessário.

### KR-016.2 — Calendário integrado

- Alternância entre dia, semana com início na segunda-feira e mês. Navegação por período, retorno a Hoje e filtros de tarefas e hábitos.
- Cadastro rápido pelo horário da semana e acesso às ações da atividade. O mês apresenta a contagem por dia e, em telas maiores, até duas atividades antes do atalho para a agenda diária.
- Consulta autenticada de rotina por intervalo com as regras de recorrência existentes.

### KR-016.1 — Agenda diária híbrida

- Linha do tempo de 24 horas com duração proporcional, colunas para sobreposições, hora atual e cadastro pelo horário.
- Painel do dia com progresso, atividades sem horário, próximas atividades e hidratação. A KR-015 permanece suspensa.

### KR-014.3 — Validação integrada

- Verificação conjunta das correções de segurança e qualidade em H2 e PostgreSQL descartável. Ensaio de backup, restauração e V6 em dados fictícios.
- O operador confirmou o backup privado restaurado, a aplicação da V6 e a disponibilidade da instância pessoal. Os requisitos de hospedagem seguem na KR-015.

### KR-014.2B — Qualidade e desempenho

- Semana de exercícios calculada por datas de calendário. Histórico de metas respeita o intervalo solicitado e compara valores exatos para determinar conclusão.
- Edição de metas e sincronização de exercícios usam bloqueios transacionais. A V6 reforça a integridade do vínculo e remove dois índices duplicados.
- A agenda abre com tarefas e rotina. Resumos e módulos secundários carregam sob demanda, com listas completas.

### KR-014.2A — Correções de segurança

- Perfil de hospedagem com TLS, cookie seguro e cabeçalhos de proxy ignorados. HTTP mantido no loopback.
- Limites de login por origem, por nome de conta entre origens e pela combinação dos dois.
- Troca administrativa de senha pelo terminal, com procedimento para revogar sessões e requisitos de logs, backup e recuperação.
- Inventário de 79 dependências empacotadas, mantidas nas versões revisadas. 33 testes aprovados em H2 e 33 em PostgreSQL 17.9 descartável.

### KR-013 — Aceitação inicial em 21/12/2026

Gustavo aprovou a identidade visual e a agenda diária para o MVP. A instância local recebeu a V5 após verificação da restauração do backup. Refinamentos adicionais de UX ficam no backlog.

### KR-013.2 — Agenda diária

- Agenda por hora com hábitos, tarefas, indicador de hora atual, edição e cadastro rápido.
- V5 adiciona data programada opcional sem preencher tarefas anteriores. Resumos e atalhos ficam em seção recolhível.

### KR-013.1 — Estrutura visual

- Tema escuro, login renovado, navegação lateral recolhível e menu compacto.
- Visão geral e Minha rotina compartilham o seletor de data. Contratos da API e persistência preservados.

### KR-012.2 — Sequências e anotações

- Sequências atuais e recordes de hábitos, metas quantitativas e hidratação, atualizados após correções nos registros.
- Anotações de dificuldades com motivo predefinido e detalhes opcionais, consultáveis no histórico da atividade.
- Migração aditiva V4 para armazenar anotações por conta, atividade e período.

### KR-012.1 — Dashboard, histórico e indicadores

- Hoje com resumo de tarefas por estado, realização dos hábitos, exercícios da semana e próximas atividades.
- Progresso com filtros de 7 e 30 dias e intervalo personalizado, indicadores de hábitos, hidratação, exercícios e metas quantitativas, gráficos e calendário.
- Consultas limitadas por intervalo e conta, usando as recorrências e metas já registradas. Tarefas sem histórico de conclusão exibem um estado de indisponibilidade.

### KR-011 — Metas, hidratação e exercícios

- Metas quantitativas diárias, semanais ou mensais com registros de progresso, histórico e arquivamento.
- Meta diária de hidratação configurável e histórico de consumo em mililitros.
- Registro de exercícios com duração, histórico e atualização automática do progresso de metas compatíveis em minutos, horas ou sessões.
- Resumo de progresso na tela **Hoje** e migração Flyway V3 aditiva.

### KR-010 — Hábitos e rotinas recorrentes

- Migração Flyway `V2__habits_and_routines.sql` aditiva com tabelas `habit`, `habit_schedule` e `habit_occurrence` (restrição única por hábito e data), sem alterar `V1`.
- Pacote `br.com.kairos.habit` com CRUD de hábitos (nome, descrição, categoria personalizável, horário, duração, data de início, frequência diária ou semanal), pausa, retomada, arquivamento, rotina diária, histórico individual e conclusão/reabertura de ocorrências.
- Linha do tempo de recorrência que preserva as ocorrências programadas ou registradas até o dia atual em alterações de recorrência, pausas e arquivamentos (vigência a partir do dia seguinte para hábitos já iniciados, retomada imediata quando o dia atual estava inativo e proteção contra avanço de `startDate` sobre ocorrências anteriores até hoje), além de tratar hábitos com início futuro e padronizar o contrato `DAILY` (`weekdays: []`).
- Fuso horário padrão `America/Sao_Paulo` em `TimeConfig` (configurável por `kairos.timezone`) e tratamento HTTP 409 para conflitos de integridade em `ApiErrors`.
- Interface web responsiva com navegação entre **Hoje**, **Tarefas** e **Hábitos**, consulta a datas anteriores, painel de histórico individual com correção de ocorrências passadas válidas e integração visual com tarefas pendentes, preservando todos os fluxos da KR-009.
- Consolidação após aceitação funcional inicial informada por Gustavo, com suíte ampliada para 16 testes automatizados aprovados em H2 e PostgreSQL 17.9 dedicado a testes.

### KR-009.1 — MVP web

- Aplicação web em Java 21, Spring Boot e Maven Wrapper, com PostgreSQL separado e migração inicial Flyway.
- Contas provisionadas pelo terminal, autenticação e logout por sessão, CSRF e limitação de tentativas de login.
- CRUD de tarefas por conta, conclusão e reabertura, validação e tratamento de erros.
- Interface responsiva, testes HTTP e unitários e documentação de arquitetura.
- Planejamento orientado ao MVP para uso pessoal com implementação predominantemente assistida por agentes de IA. O protótipo de console e os registros TIKADO foram preservados.

### KR-009 — Consolidação

- Aceitação funcional inicial do MVP local registrada a partir da validação informada por Gustavo.
- Envio do formulário de login explicitamente por POST, com validação de usuário e limite de senha em bytes.
- Validação de duração inteira e dos caracteres aceitos pelo PostgreSQL nos textos de tarefas.
- Exclusão preventiva de arquivos de credenciais e backups adicionais pelo Git.

### Adicionado

- Definição da visão e dos objetivos do produto.
- Planejamento inicial das funcionalidades.
- Roadmap de desenvolvimento dividido em 12 fases.
- Criação do projeto Java 21 no IntelliJ IDEA.
- Inicialização do repositório Git local.
- Padronização da branch principal como main.
- Estrutura inicial de diretórios.
- README.md para apresentação do projeto.
- PRODUCT.md para documentação da visão do produto.
- ROADMAP.md para planejamento técnico.
- PROJECT_STATUS.md para acompanhamento das atividades.
- AGENTS.md para orientação dos agentes de inteligência artificial.
- SECURITY.md para diretrizes de segurança e privacidade.
- CHANGELOG.md para registro das alterações relevantes.
- LEARNING_LOG.md para acompanhamento da evolução técnica do desenvolvedor.

- Seção de documentação no README.md com links relativos para os documentos existentes.
- Definição da estratégia inicial de licenciamento (DT-011): repositório público com direitos autorais reservados, sem licença de código aberto inicialmente.
- Primeiro commit do projeto (`99fee7a`) com os oito documentos iniciais e o `.gitignore`.
- Publicação inicial do repositório público no GitHub (`origin/main`) com upstream configurado.
- Pacote base `br.com.tikado` e primeira implementação Java (`src/br/com/tikado/Main.java`), fornecendo ponto de entrada executável em console com mensagens de boas-vindas do TIKADO (DT-012).

### Alterado

- Personalização do .gitignore para excluir configurações locais da IDE, arquivos de compilação, possíveis credenciais e dados pessoais.
- Atualização do PROJECT_STATUS.md com o progresso da documentação inicial, verificações realizadas e pendências.
- Atualização do LEARNING_LOG.md com os conceitos e comandos de Git e UTF-8 apresentados.
- Registro da decisão inicial de licenciamento (DT-011) no README.md e no PRODUCT.md.
- Consolidação do PROJECT_STATUS.md com a verificação local do patch REV-001 a REV-006, registro da DT-011, evidências da revisão pré-publicação e atualização das pendências da TK-002.
- Consolidação documental final da TK-002 no PROJECT_STATUS.md, ROADMAP.md e LEARNING_LOG.md, publicada no commit `7703685` em `origin/main` com sincronização das fontes do projeto.
- Atualização do README.md e do PRODUCT.md para refletir a existência do ponto de entrada inicial executável em console (`br.com.tikado.Main`) e as limitações atuais sem funcionalidades de negócio.
- Consolidação documental da TK-003 no PROJECT_STATUS.md, ROADMAP.md e LEARNING_LOG.md, registrando o encerramento formal da TK-002, a implementação e os testes (incluindo diagnóstico intencional de erro de sintaxe) de `Main.java`, os conceitos de fundamentos de Java e `index.lock` apresentados, e a preparação para a TK-004 (publicada no commit `d83de75`).
- Renomeação integral do projeto de `TIKADO` para `KAIROS` como nome provisório do produto (`TK-008` / `DT-013`), preservando integralmente o histórico Git, os registros históricos e as alterações locais em andamento da `TK-007`.
- Adoção do slogan principal `"Faça o tempo ter propósito."` na aplicação e na documentação (`DT-014`).
- Migração da estrutura de pacotes Java de `br.com.tikado` para `br.com.kairos` (`Main`, `model.Tarefa` e `service.GerenciadorTarefas`), incluindo diretórios, declarações de pacotes, imports, mensagens de console e arquivo de módulo local do IntelliJ (`kairos.iml`) (`DT-015`).
- Adoção do prefixo `KR` para identificação das atividades futuras no roadmap e na governança, mantendo os identificadores históricos `TK-000` a `TK-008` para rastreabilidade (`DT-016`).
- Atualização de `README.md`, `AGENTS.md`, `SECURITY.md`, `CHANGELOG.md`, `docs/PRODUCT.md`, `docs/ROADMAP.md`, `docs/LEARNING_LOG.md` e `docs/PROJECT_STATUS.md` para refletir a nova identidade `KAIROS`, a renomeação do repositório público para `gustavoamaralv/kairos` (`origin` atualizado) e a consolidação documental da `TK-008`.

### Corrigido

- Registro da versão exata do JDK no PROJECT_STATUS.md para Eclipse Temurin 21.0.13.1, confirmada via terminal.
- Remoção segura de bloqueio residual `.git/index.lock` no repositório local após verificação de processos Git ativos, sem perda de alterações.

### Segurança

- Definição da estratégia de separação entre código público e armazenamento privado.
- Estabelecimento de diretrizes preventivas contra exposição de informações sensíveis.
- Definição de limites e responsabilidades para utilização de agentes de inteligência artificial.
- Separação entre registros públicos de aprendizado e avaliações pessoais detalhadas.
- Restrição das regras de exclusão de data e private à raiz do projeto, preservando futuros pacotes Java com esses nomes.
- Restrição da API da fase 07 a ambiente controlado com dados fictícios até a implementação e validação dos controles de segurança aplicáveis.

## Convenções

As alterações serão organizadas nas seguintes categorias, quando aplicáveis:

- Adicionado: novas funcionalidades ou recursos.
- Alterado: modificações em funcionalidades existentes.
- Corrigido: correções de erros.
- Removido: funcionalidades ou recursos removidos.
- Descontinuado: recursos previstos para remoção futura.
- Segurança: alterações relacionadas à proteção do sistema e dos dados.

A seção Unreleased reúne alterações que ainda não fazem parte de uma versão oficialmente lançada.

As versões serão identificadas progressivamente conforme a maturidade do projeto.

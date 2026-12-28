# Continuidade do KAIROS

## KR-020 — Diário, Heatmaps, Recuperação de senha, Treinos integrados e Redesign UX (`V13`/`V14`)

- **Estado atual (28/12/2026):** consolidado e publicado na branch **`main`** (`e2780ef`, `origin/main`, fast-forward a partir de `feat/kr0171-insights`). Inclui `KR-017.1/2/3`, `KR-019.1` (`4d592b5`), `V13` e `V14`, pronto para continuidade (ex.: Claude Code). Servidor local rodando em `http://127.0.0.1:8080` conectado ao PostgreSQL 17.9 local (`127.0.0.1:54329`, esquema na versão `V14`).
- **Correções entregues:**
  - `InsightsService.java`: removida trava `hasStarted(...)` que escondia atividades marcadas como `MISSED` hoje antes do horário programado; incluídas tarefas sem `scheduledDate` (`DONE`/`MISSED`) usando a data de conclusão ou de marcação `MISSED` em `activity_state_change`.
  - `TaskRepository.java` / `TaskService.java`: novo método `findUnscheduledMissed` / `unscheduledMissed`.
  - `ActivityHistory.java`: proteção defensiva contra `NoSuchElementException` ao atualizar registro `MISSED` sem histórico prévio.
  - `app.js`: corrigido texto contraditório em *Motivos de não realização* quando há não realizações sem motivo informado.
- **Migração `V13__daily_journal_and_reviews.sql`:**
  - Tabelas `daily_checkin` e `weekly_review` (pacote `br.com.kairos.journal`, `JournalController` em `/api/journal/checkins` e `/api/journal/reviews`).
  - `GET /api/insights/heatmap?mode=month|year&year=AAAA&month=MM`, insights por categoria, recordes do período e correlação com humor/energia em `InsightsService`.
- **Migração `V14__password_reset_and_workout_plans.sql`:**
  - Colunas `reset_code_hash`, `reset_expires_at`, `reset_attempts`, `reset_last_sent_at` em `kairos_user`. Endpoints `POST /api/auth/forgot-password` e `POST /api/auth/reset-password` (liberados em `SecurityConfig` e cobertos por `LoginRateLimitFilter`).
  - Tabela `workout_plan` (pacote `br.com.kairos.exercise`, `WorkoutPlanController` em `/api/workouts`, `POST /api/workouts/{id}/complete` registra exercício, atualiza metas vinculadas e conclui na rotina).
- **Antecipação de hábitos e melhorias UX:**
  - `HabitOccurrence`, `RoutineItem`, `RoutineService` e `HabitController`: conclusão antecipada de hábitos futuros com `confirmedScheduledDate`, preservando a ocorrência na data programada com `completedEarly = true` (selo verde **`Concluída antecipadamente`** na Minha Rotina e contagem em **Insights -> Antecipadas**).
  - Minha Rotina: hidratação rápida atualizada para `+50 ml`, `+100 ml`, `+250 ml` e `+500 ml`.
  - Tarefas: recorrência (`Não repetir / Todos os dias / Dias específicos`) e janela de tempo (`Horário fixo / Início e fim`).
  - Redesign visual aprovado em prévia: **Metas** (questionário em 4 passos + resumo ao vivo), **Progresso** (4 KPIs, gráfico vertical diário, barras por categoria e cards de metas), **Exercícios** (KPIs semanais + treinos programados) e **Insights** (4 abas: *Resumo · Dificuldades e Motivos · Heatmap · Humor e Energia*, **mantendo o Heatmap atual intacto**).
- **Validação executada:**
  - `.\mvnw.cmd -o test`: `70` executados, `69` aprovados, `0` falhas, `0` erros, `1` ignorado exclusivo de PostgreSQL (`vinculoAguardaEdicaoEmTransacaoPostgres`).
  - Flyway no PostgreSQL 17.9 local: `v12 -> v13 -> v14` aplicadas com sucesso sem perda de dados.
  - Probe HTTP na porta `8080`: `/` -> `200`; `/api/workouts`, `/api/insights`, `/api/insights/heatmap`, `/api/journal/checkins` -> `401` sem sessão.
- **Próximos passos recomendados para Claude Code / próxima sessão:**
  1. Ouvir e aplicar as **correções pós-teste** que Gustavo já sinalizou ter para a próxima sessão.
  2. Testar visualmente (desktop e mobile 390/320 px) as novas telas de **Metas**, **Progresso**, **Exercícios**, **Diário** e **Insights**, conferindo alinhamento e estados vazios.
  3. Validar `POST /api/auth/forgot-password` e `reset-password` com SMTP real (configurado via `.\kairos.cmd smtp` em `private\mail.properties`).
  4. Avaliar `PUT /api/workouts/{id}` para edição de treinos programados e trocar `new Locale("pt", "BR")` por `Locale.of("pt", "BR")` em `InsightSuggestions.java`.
  5. Antes de fazer merge na `main`, rodar a suíte completa contra PostgreSQL 17.9 descartável e garantir backup frio da instância pessoal.
- **Como iniciar o ambiente local nesta máquina:**
  - PostgreSQL local: `data\kairos-local\postgresql\bin\pg_ctl.exe` com cluster `data\kairos-local\cluster` (porta `54329`, banco `kairos_local`, usuário `kairos_app`, senha DPAPI em `data\kairos-local\app.dpapi`).
  - Launcher: `.\kairos.cmd` na raiz (carrega `private\mail-password.dpapi` se existir e chama `data\kairos-local\kairos.cmd`).

## KR-019.1 — Minha Rotina

- **Retomada e exclusividade:** iniciada em `23/12/2026` sobre `HEAD` `198d0bc` (`V11` confirmada na `main` pública e na instância pessoal pelo operador), na branch `feat/kr0171-insights`, preservando integralmente todas as alterações locais não commitadas da `KR-017.1/2/3` sem stash, reset, commit, merge, push ou integração não autorizada de Insights. Exclusividade de escrita confirmada antes de qualquer edição (ausência de `.git/index.lock` e última modificação anterior às `01:30`).
- **Migração aditiva e backend (`V12`):**
  - Criada `V12__routine_categories_observations_and_exclusions.sql` (finais de linha LF, preservando `V1`–`V11` intactas), adicionando `task.category VARCHAR(40)`, `task.observation VARCHAR(500)`, `habit_occurrence.observation VARCHAR(500)` e `habit_occurrence.deleted BOOLEAN NOT NULL DEFAULT FALSE`.
  - Tarefas passaram a aceitar `category` opcional (até 40 caracteres) em `POST /api/tasks` e `PUT /api/tasks/{id}`, além de observação dedicada em `PATCH /api/tasks/{id}/observation` (sincronizada quando `MISSED` registra detalhes e preservada em reaberturas).
  - Ocorrências de hábitos passaram a suportar observação individual por data em `PATCH /api/habits/{id}/occurrences/{date}/observation`, atualização opcional de `name`, `category` e `description` nos escopos de série `THIS_AND_FOLLOWING` e `ALL` em `PATCH /api/habits/{id}/occurrences/{origin}/scheduling`, e exclusão em `DELETE /api/habits/{id}/occurrences/{origin}?scope=ONLY_THIS|THIS_AND_FOLLOWING&selectedDate=AAAA-MM-DD`. A exclusão individual (`ONLY_THIS`) marca `habit_occurrence.deleted = true` (suprimindo a ocorrência em `RoutineService` para não reaparecer ao recarregar/reiniciar, sem apagar `activity_state_change` nem `activity_schedule_change`); `THIS_AND_FOLLOWING` encerra a recorrência a partir da data selecionada e suprime ocorrências daquela data em diante, preservando 100% dos registros históricos anteriores.
  - `GET /api/progress` passou a incluir `categories`, consolidando conclusões de tarefas e hábitos com categoria no período solicitado (agrupamento case-insensitive, sem duplicar após reaberturas, ignorando `CANCELLED` e ocorrências excluídas, e mantendo atividades sem categoria fora de `categories` mas contabilizadas normalmente no progresso diário).
- **Navegação, interface e cadastro unificado:**
  - **Minha rotina** posicionada acima de **Visão geral** no menu lateral e definida como tela inicial após o login (`Visão geral` mantém integralmente o calendário Dia/Semana/Mês).
  - Reprodução fiel da imagem de referência aprovada por Gustavo (registrada em `docs/DESIGN_SYSTEM.md`): fundo preto `#09090B`, destaque roxo `#36244F` no menu lateral, navegação de datas compacta (`<`, seletor de calendário e `>`), cartões grafite `#201F26` de **Progresso do dia** (barra fina roxa `#9F7EF8`, diferenciando `—` / `Sem atividades programadas` de progresso parcial `X%` / `X de Y realizadas`) e **Hidratação** (ícone azul de duas gotas, barra fina azul `#4DA3FF`, meta e botões `+100 ml` e `+250 ml`), botão `+ Adicionar`, painel único `#141418` com divisórias discretas, dois quadrados de estado à esquerda (`✓` verde e `✕` vermelho, apagados quando pendentes, destacando apenas o selecionado e permitindo desmarcar), nome riscado e atenuado quando concluída, horário fixo ou intervalo abaixo do nome, categoria discreta, menu de três pontos `⋮` à direita e estado vazio centralizado `"Crie sua rotina"` + `"Adicionar tarefa"`.
  - Formulário unificado de criação e edição reutilizando `Task` para atividades únicas (`Não repetir`) e `Habit` para recorrentes (`Todos os dias` ou `Dias específicos`), com 12 opções de categorias variadas + categoria personalizada, descrição opcional e modo `Horário fixo` (sem duração obrigatória, mantendo acessíveis atividades sem horário) ou `Intervalo (início e fim)` com cálculo automático da duração.
- **Validação executada:**
  - **Node.js (`src/test/js/agenda.test.cjs`):** `14` executados, `14` aprovados, `0` falhas.
  - **Maven offline em H2 (`.\mvnw.cmd -o test`):** `68` executados, `67` aprovados, `0` falhas, `0` erros e `1` ignorado exclusivo de PostgreSQL (`vinculoAguardaEdicaoEmTransacaoPostgres`).
  - **Maven offline em PostgreSQL 17.9 descartável (`127.0.0.1:54419`):** `68` executados, `68` aprovados, `0` falhas, `0` erros e `0` ignorados (Flyway aplicou `V1`–`V12`, incluindo ensaio `V11 -> V12` em schema isolado; cluster encerrado ao final).
  - **Persistência pós-reinício em PostgreSQL 17.9 descartável (`127.0.0.1:54420` / `18192`):** confirmada preservação de tarefa categorizada, observação, conclusão, hidratação, `Progresso por categoria`, isolamento entre contas (`404`) e não reaparecimento de ocorrência excluída (`ONLY_THIS`) após encerramento completo da JVM e reinício do cluster PostgreSQL (encerrados ao final).
  - **Prévia funcional isolada e Chrome Headless E2E:** prévia ativa em [127.0.0.1:18191](http://127.0.0.1:18191/) com H2 em memória, cookie `KAIROS_KR0191` e contas fictícias `rotina.demo` e `rotina.vazia` (senha `Previa-Kairos-0191!`). Chrome Headless validou estado vazio, cadastro único e recorrente, intervalo com cálculo de duração, estados e reaberturas, observação, exclusão de ocorrência com reload da página, integração em `Progresso por categoria`, calendário em `Visão geral`, zero erros de console e zero estouro horizontal em `1440`, `390` e `320 px`. Capturas salvas em `target/kr0191/` (`comparacao-referencia.png`, `minha-rotina-1440.png`, `minha-rotina-390.png`, `estado-vazio-1440.png` e `cadastro-unificado-1440.png`).
- **Próxima etapa:** aguardando aprovação visual e funcional de Gustavo. Após aprovação, definir se a consolidação da `KR-019.1` para a instância pessoal (`V11 -> V12`) será empacotada isoladamente a partir de `198d0bc` (sem integrar `KR-017.1/2/3`) ou em conjunto, preparando backup frio verificado e ensaio de recuperação conjunta antes de qualquer operação no ambiente pessoal.

## KR-017.3 — Sugestões personalizadas em Insights

- Gustavo aprovou a KR-017.2 funcional e visualmente e autorizou a KR-017.3 na mesma branch, preservando as alterações anteriores. Relato de produto: excesso de informações e dificuldade de interpretação. Por isso as sugestões ocupam um único cartão compacto no topo e a revisão ampla de UX/UI foi registrada no roadmap como próxima prioridade após a KR-017.
- Implementação. `InsightSuggestions` (mesmo pacote `progress`) aplica regras Java locais sobre os indicadores já calculados e devolve no máximo 3 sugestões (título, justificativa e ação), na ordem: motivo recorrente, atividade com mais dificuldade, tarefas concluídas após o horário e dia da semana com menor conclusão. Sem dados suficientes (menos de 5 resultados), não há sugestões e a tela informa isso. Limiares: motivo com ao menos 3 ocorrências e 40% das não realizações (motivo "Outro" não gera sugestão); atividade com ao menos 3 avaliações, 2 não realizações e 50%; atraso em ao menos 3 tarefas e 40% das concluídas com pontualidade medida; dia com ao menos 5 avaliações e 20 pontos abaixo da média. Sem diagnósticos, alterações automáticas, chamadas externas, migração ou dependência.
- Testes. 7 de 7 aprovados: 4 unitários das regras (`InsightSuggestionsTest`) e 3 de Insights em `TrackingHttpTest` (H2), incluindo o novo cenário com dados suficientes, insuficientes e isolamento de conta. A suite completa, os testes JavaScript e o PostgreSQL não foram reexecutados nesta etapa (a KR-017.2 teve 13 em H2 e 11 em JavaScript).
- Prévia em [127.0.0.1:18173](http://127.0.0.1:18173/) com H2 em memória, cookie `KAIROS_KR0173` e conta fictícia `insights.analise` / `Previa-Kairos-0172!`. Chrome headless verificou filtros (nenhuma sugestão em 7 e 30 dias; uma em 90 dias), listas, ausência de erros de script, logout e layout em 1440, 390 e 320 px. Capturas em `target/kr0173/`. A prévia anterior (18172) foi encerrada. Aguardando aprovação de Gustavo.

## KR-017.2 — Análise de dificuldades e padrões em Insights

- Gustavo aprovou a KR-017.1 funcional e visualmente, confirmou a exclusividade de escrita e autorizou a KR-017.2 na branch `feat/kr0171-insights`. As alterações locais da KR-017.1 foram preservadas (sem stash, reset, commit, merge ou push).
- Implementação. `InsightsService` reaproveita os resultados da KR-017.1 e acrescenta motivos (consulta única por conta ao histórico de estados existente), sem motivo, ranking e dias da semana. `InsightsController` não mudou. A interface reusa a lista de atividades e acrescenta gráficos horizontais compactos (`app.js`, `app.css`) nas cores aprovadas. Sem migração, sem dependência.
- Regras. Só entram resultados realizados ou não realizados que já chegaram à data e ao horário programados. Pendentes, cancelados e futuros ficam fora. Amostra pequena: menos de 3 avaliações por item no ranking e menos de 5 por dia da semana, sinalizada sem conclusão comportamental. Dia sem dados mostra "Sem dados".
- Testes. `TrackingHttpTest` em H2: 13 executados, 12 aprovados, 0 falhas, 0 erros e 1 ignorado (exclusivo de PostgreSQL). O novo teste cobre motivos, sem motivo, ranking, dias da semana, exclusão de futuros e cancelados e isolamento de conta. Suíte JavaScript: 11 de 11. PostgreSQL não foi executado nesta etapa.
- Prévia em [127.0.0.1:18172](http://127.0.0.1:18172/) com H2 em memória, cookie `KAIROS_KR0172` e conta fictícia `insights.analise` / `Previa-Kairos-0172!`. Chrome headless validou os três filtros, as listas, a ausência de erros de script, o logout e o layout em 1440, 390 e 320 px sem rolagem horizontal. Capturas e roteiro em `target/kr0172/`. A prévia da KR-017.1 (porta 18171) não foi alterada. Aguardando aprovação visual e funcional de Gustavo.

## KR-017.1 — Estrutura e indicadores de Insights

- Início na branch `feat/kr0171-insights`, a partir de `198d0bc`, com árvore limpa e a main pública conferida. Gustavo confirmou exclusividade de escrita e aprovação do protótipo.
- Gustavo confirmou a instalação pessoal da V11. Após um timeout HTTP, executou `Diagnosticar-KR0166.ps1`, que retornou `APROVADO | V11 e HTTP confirmados. Nenhuma migracao ou restauracao executada nesta retomada.` Segundo o operador, os checksums Flyway foram conferidos, a interface retornou HTTP 200 e os endpoints protegidos retornaram HTTP 401 e 403 conforme esperado.
- Checkpoint. Insights usa a recorrência compartilhada com Progresso e a classificação de pontualidade da V11. A API consulta a conta autenticada e calcula os indicadores a partir dos registros existentes.
- Validação técnica concluída. `TrackingHttpTest` em H2 teve 11 aprovações, zero falhas e zero erros. O cenário que exige PostgreSQL foi pulado. A suíte JavaScript teve 11 aprovações. O teste de Insights cobriu autenticação, isolamento, filtros, legados, pendências, datas futuras, cancelamentos e recálculo após reabertura.
- Prévia em [127.0.0.1:18171](http://127.0.0.1:18171/) com H2 em memória, cookie exclusivo e conta fictícia `insights.demo`. Chrome headless verificou os filtros, quatro listas de atividades, logout e o layout em 1440, 390 e 320 px. As capturas ficam em `target/kr0171/`. Próxima etapa é a aprovação visual e funcional por Gustavo.

## KR-016.6 — Conclusão antecipada e pontualidade de tarefas

- Início na branch `feat/kr0166-task-punctuality`, a partir de `0d7bb8d`, com árvore limpa. Gustavo confirmou o encerramento da sessão anterior, a exclusividade de escrita e o escopo. A implementação e a validação usam dados fictícios.
- Checkpoint. A V11 e a interface de conclusão estão implementadas. As duas rotas de conclusão exigem confirmação vinculada à data futura e compartilham o mesmo serviço. Os 11 testes JavaScript existentes passaram.
- Validação. PostgreSQL 17.9 descartável com 25 cenários aprovados após a reexecução dirigida do teste de agenda, ajustado para enviar a confirmação exigida. O ensaio V10 → V11 preservou a programação, o estado e o histórico fictícios e manteve nula a conclusão real desconhecida. O cluster de testes foi encerrado.
- Prévia em [127.0.0.1:18167](http://127.0.0.1:18167/), com H2 em memória, cookie exclusivo e dados fictícios. Chrome headless validou as três classificações, os dados incompletos e legados, o cancelamento da confirmação e o ciclo de conclusão e reabertura em 1440 e 390 px. Capturas em `target/kr0166/`. Banco e instância pessoal preservados.
- Em 23/12/2026, Gustavo aprovou a entrega funcional e visual e autorizou commit, integração fast-forward e push para a `main`. A consolidação reaproveita as evidências acima e confere as migrações V1–V10 contra o artefato público V10.
- Artefato para manutenção em `target/kr0166/build/target/kairos-0.1.0-SNAPSHOT.jar`, SHA-256 `965C31DF3A4DA6E7FBCE68115A65332405CEDEE0C1FA5D754DF205E2D996F91D`. As migrações V1–V10 são idênticas byte a byte às do JAR público V10. A V11 é a única migração nova.
- Roteiros locais de manutenção em `target/kr0166/private/`, fora do Git. O backup frio com WAL e tablespace externos e o ensaio V10 → V11 passaram em uma fixture fictícia. A manutenção da instância pessoal fica a cargo do operador, conforme `RECUPERACAO.md` nessa pasta.

## KR-018 — Estabilização e acesso pessoal

- Início na branch `feat/kr0165-habit-scheduling` (HEAD em `2e85373`), preservando integralmente todas as alterações locais da KR-016.5A/B/C (`V8`, `V9`, código-fonte, testes e evidências em `target/kr0165/`). Exclusividade de escrita verificada antes de qualquer edição (ausência de `.git/index.lock` e última modificação anterior às 17h30).
- Escopo autorizado: estabilização para uso diário local com tela inicial de login/cadastro/confirmação, cadastro por e-mail único com senha e verificação por código de 6 dígitos (validade de 10 minutos, uso único, limite de 5 tentativas e cooldown de reenvio de 60 segundos, sem ativar contas não verificadas), login por e-mail preservando contas legadas e seus registros, isolamento por conta, persistência em PostgreSQL após reinício, configuração privada de e-mail fora do Git e inicialização local reutilizando o launcher existente. Novas funcionalidades ficam suspensas até a estabilização.
- Checkpoint de implementação:
  - Referência consultada pontualmente apenas em arquivos versionados (`git show HEAD:...`) do FinanceControl Web (`V4__email_verification.sql`, `Usuario.java`, `EmailVerificationService.java`, `AuthController.java`, `AuthRateLimiter.java`), sem modificar aquele projeto e sem acessar arquivos não rastreados, credenciais ou dados privados.
  - Migração aditiva `V10__email_registration_and_verification.sql` amplia `kairos_user.username` para `VARCHAR(254)` e adiciona `email` (`UNIQUE`), `email_verified` (`DEFAULT TRUE`), `verification_code_hash`, `verification_expires_at`, `verification_attempts` e `verification_last_sent_at`.
  - Backend implementado sem adicionar dependências ao `pom.xml` (preservando as 79 dependências auditadas da `KR-014.2A` e o build offline): `EmailVerificationService`, `RegistrationController`, `VerificationMailSender` e `SmtpVerificationMailSender` (cliente SMTP nativo em JDK 21 com `STARTTLS`/TLS 1.2–1.3, validação de identidade `HTTPS` em hosts externos, `AUTH PLAIN`/`AUTH LOGIN` e retorno `503` sem expor dados sensíveis em logs). `LoginRateLimiter` e `LoginRateLimitFilter` estendidos para e-mails de até 254 caracteres e cotas específicas em `/api/auth/register`, `/api/auth/resend-verification` e `/api/auth/verify-email`, mantendo CSRF e BCrypt custo 12.
  - Interface inicial (`index.html`, `app.css`, `app.js`) atualizada com alternância acessível entre **Entrar** (e-mail ou usuário legado), **Criar conta** e **Confirmar código** (com botão de reenvio), preservando todos os fluxos de calendário e histórico da `KR-016.5A/B/C`.
  - Configuração de e-mail externalizada fora do Git via `spring.config.import=optional:file:${KAIROS_MAIL_CONFIG:./private/mail.properties}` e variáveis `KAIROS_MAIL_*` / `MAIL_*`. Criado `kairos.cmd` na raiz delegando ao launcher existente `data\kairos-local\kairos.cmd` com leitura opcional em memória de `private\mail-password.dpapi` (DPAPI Windows).
- Validação concluída:
  - **Node.js (`src/test/js/agenda.test.cjs`):** `11` executados, `11` aprovados, `0` falhas.
  - **Maven offline em H2:** `54` executados, `53` aprovados, `0` falhas, `0` erros e `1` ignorado exclusivo de PostgreSQL.
  - **Maven offline em PostgreSQL 17.9 descartável (`127.0.0.1:54418`):** `54` executados, `54` aprovados, `0` falhas, `0` erros e `0` ignorados (Flyway aplicou `V1` a `V10`).
  - **Empacotamento oficial:** JAR candidato em `target/kr018/build/target/kairos-0.1.0-SNAPSHOT.jar` (`SHA-256: 64BFAC4E1EEE0454271ED522C94E7473CCBC391ED5A3A058BD6D4CBD888C296C`), com `V1` a `V9` conferidas byte a byte contra o JAR anterior (`target/kr0165/history-build/target/kairos-0.1.0-SNAPSHOT.jar`) e `V10` + estáticos conferidos por SHA-256 contra as fontes.
  - **Migração `V7 -> V10`, isolamento e persistência pós-reinício (`target/kr018/VerifyUpgradeAndRestart.java`):** base PostgreSQL 17.9 descartável (`kr018_preview`) iniciada com o JAR publicado da `V7` e povoada com conta legada (`legado.diario`), migrada automaticamente pelo JAR candidato (`V7 -> V8 -> V9 -> V10`), validando preservação da conta legada, cadastro e verificação por SMTP real em loopback (`127.0.0.1:25180`) de duas contas fictícias (`ana.ficticia@kairos.local` e `bruno.ficticio@kairos.local`), bloqueio de login antes da verificação (`401`), uso único do código (`400`), isolamento cruzado (`404`), logout (`204 -> 401`), encerramento completo do processo e reinicialização com invalidação do cookie anterior (`401`) e preservação integral de todas as contas e registros no PostgreSQL.
  - **Chrome headless (`target/kr018/browser-check.mjs`):** fluxo completo de cadastro, captura SMTP do código, confirmação, login e logout para `clara.ficticia@kairos.local`, zero erros de console e zero estouro horizontal em `1440`, `390` e `320 px` nas três abas. Capturas `tela-login.png`, `tela-cadastro.png`, `tela-verificacao.png` e `painel-autenticado.png` em `target/kr018/`.
- Consolidação autorizada por Gustavo (`KR-018` + `KR-016.5A/B/C`):
  - **Revisão direcionada de segurança:** `SmtpVerificationMailSender` endurecido para falhar fechado caso TLS 1.2/1.3 não esteja disponível ou caso o servidor omita/remova `STARTTLS` no `EHLO` pré-TLS (proteção contra downgrade/stripping), validação pós-handshake da sessão TLS, higienização estrita contra caracteres de controle (`\0`, `\r`, `\n`) em credenciais SASL e endereços do envelope SMTP (`MAIL FROM`/`RCPT TO` validados contra `EMAIL_PATTERN`), limite de tamanho (`2048`) e quantidade de linhas (`64`) nas respostas SMTP e fechamento garantido de sockets em falhas de upgrade TLS. `AccountService` filtra `Account::emailVerified` em `loadUserByUsername` e `rotatePassword` (mitigando diferença temporal de `DisabledException` frente a contas inexistentes e impedindo rotação administrativa em cadastros não confirmados), e `EmailVerificationService.register` executa `saveAndFlush` antes do envio SMTP. Sete testes direcionados reexecutados e aprovados (`7/7`, `0` falhas), reaproveitando os `54` testes PostgreSQL e `11` testes Node aprovados.
  - **JAR oficial final e conferência de hashes:** processos temporários da prévia encerrados; `V8`, `V9` e `V10` padronizadas em LF; JAR reempacotado em `target/kr018/build/target/kairos-0.1.0-SNAPSHOT.jar` com **`SHA-256: 4ED0001071B80BAF96C9621F89135B8DE585019DD74DC2E9F0EFA786953B2BA5`**. `jar --validate` aprovado no artefato `.jar.original`; `V1` a `V7` idênticas byte a byte ao JAR pessoal instalado (`BD4C494701CA3D989AEDA3E73EBD9301754163907D7A49951C04ED5A1D813B83`); `V8`, `V9`, `V10` e os 3 estáticos (`index.html`, `app.css`, `app.js`) idênticos por SHA-256 às fontes revisadas.
  - **Roteiros privados `V7 -> V10` e `kairos.cmd`:** criados em `target/kr018/private/` (fora do Git) `Base-KR018.ps1`, `Verify.java`, `Configurar-SMTP-KR018.ps1`, `Ensaio-KR018.ps1`, `Atualizar-KR018.ps1` e `RECUPERACAO.md`, reaproveitando integralmente a arquitetura validada da `KR-016.4` e integrados aos subcomandos `.\kairos.cmd smtp`, `.\kairos.cmd ensaio`, `.\kairos.cmd resolver-pid`, `.\kairos.cmd atualizar` e `.\kairos.cmd`. Validados em fixture PostgreSQL 17.9 fictícia (`55490`/`18490`) com WAL externo e tablespace (`ENSAIO_FICTICIO_V7_V10=OK`, `BLOQUEIO_DIVERGENCIA_FICTICIO=OK` e `ATUALIZACAO_FICTICIA_V7_V10=OK`), sem nenhuma conexão ou manutenção no banco pessoal (`54329`).
- Funcionalidades futuras registradas no roadmap (suspensas até a consolidação da estabilização): (1) acompanhamento e gerenciamento de tarefas e hábitos; (2) heatmaps mensais e anuais de consistência; (3) insights por categoria, recordes, dificuldades e correlações com humor e energia; (4) diário rápido e revisão diária/semanal com ajustes de metas.

## KR-016.5C — Histórico de reagendamentos

- Gustavo aprovou a KR-016.5B e autorizou a continuidade na mesma branch. Exclusividade de escrita mantida na sessão e alterações anteriores conferidas.

- A confirmação exibe a programação anterior e a nova, com observação opcional de até 500 caracteres. O histórico individual reúne eventos de programação e de estado. O histórico da recorrência tem consulta própria e registra uma linha por alteração de série.
- A V9 foi validada sobre dados fictícios migrados da V8. Maven offline em H2 com 46 aprovações e um teste exclusivo de PostgreSQL ignorado. PostgreSQL 17.9 descartável com 47 aprovações. Sem falhas nas duas suítes. Dez testes Node passaram.
- O Chrome verificou cancelamento sem registro, confirmação por arraste com observação, edição manual com observação em branco e mudança de série contabilizada uma única vez. Capturas `historico-confirmacao-arraste.png`, `historico-tarefa.png` e `historico-recorrencia.png` em `target/kr0165/`.
- JAR oficial em `target/kr0165/history-build/target/kairos-0.1.0-SNAPSHOT.jar`, SHA-256 `FF6FD9EB1B72B7CF23AB84CBCE82D572CE34B4D64834B0086C6CA0CF5FA29099`. V1–V8 conferidas byte a byte contra o JAR anterior. V9 e estáticos conferidos com as fontes.
- Prévia isolada em [localhost:18166](http://localhost:18166/), com H2 volátil e conta fictícia `demo.agenda` / `Demo-Ficticia-0165!`. Aguardando aprovação de Gustavo.

## KR-016.5B — Arrastar e soltar na agenda

- Gustavo aceitou a KR-016.5A e autorizou a KR-016.5B na mesma branch, com a exclusividade de escrita já confirmada e as alterações anteriores preservadas.

- Checkpoint. A confirmação usa os endpoints existentes e a grade mantém o bloco original até a resposta. A semana aceita a coluna de outro dia e a agenda diária usa as setas de navegação como destinos adjacentes. O toque é iniciado pela alça do bloco.

- Validação. Dez testes Node passaram. O Chrome validou tarefas e hábitos nas grades diária e semanal, mudança pelas setas adjacentes e entre colunas, colisão de hábito com posição anterior mantida, confirmação, cancelamento, toque e preservação da duração. Um cenário adicional validou a alternativa manual por teclado e o encaixe em 23:55, mantendo a duração ao atravessar a meia-noite. A sessão da prévia usa H2 volátil e dados fictícios.
- JAR Maven/Spring Boot em `target/kr0165/drag-build/target/kairos-0.1.0-SNAPSHOT.jar`, SHA-256 `1B4DEC3DE4FA0AF3D7247EEA6232619CBC4573EC26BF60A48CB626868D5FA409`. V1–V8 e estáticos conferidos. Prévia em [localhost:18166](http://localhost:18166/), com a conta fictícia `demo.agenda` e senha `Demo-Ficticia-0165!`. Capturas e roteiros em `target/kr0165/`.
- Na agenda diária, o dia adjacente recebe o último horário indicado durante o arraste. Na semana, o horário é calculado na coluna sob o ponteiro. As opções manuais permanecem no menu contextual. Aguardando aprovação de Gustavo.

## KR-016.5A — Escopos de edição e exceções de hábitos

- Início na branch `feat/kr0165-habit-scheduling`, criada de `main` em `2e85373` com árvore limpa e exclusividade de escrita confirmada por Gustavo.
- Gustavo informou que a KR-016.4 foi publicada e confirmou a atualização pessoal para V7 após restauração e verificação do backup.
- Campos aprovados. Uma ocorrência permite data, horário e duração. A série permite frequência, dias da semana, horário e duração. Nome, descrição, categoria e data inicial ficam no cadastro.
- Vigência aprovada. “Esta e as próximas” começa na data selecionada, limitada inferiormente a hoje. “Todas” começa hoje e exige confirmação explícita. A edição individual mantém a identidade e o histórico inclusive para ocorrências com estado registrado.

- Checkpoint. A V8 separa data original e efetiva, preserva a FK dos eventos e versiona horário e duração. A agenda e o histórico por intervalo usam a data efetiva. O menu contextual oferece os três escopos com confirmação de toda a recorrência.

- Validação concluída. Maven offline em H2 em memória com 45 aprovações, zero falhas e um teste exclusivo do PostgreSQL ignorado. PostgreSQL 17.9 descartável com 46 aprovações e zero falhas ou ignorados. V7 → V8 validada com linhas fictícias e histórico em ambos os bancos. Os nove testes Node passaram. O cluster descartável da porta 54465 foi encerrado.
- Maven/Spring Boot offline gerou `target/kr0165/build/target/kairos-0.1.0-SNAPSHOT.jar`. SHA-256 do JAR final `EC88C387CDA14FBD85140D04961C8A957DB913B997E3F025DA0B78B22B6F320F`. V1 a V7 conferidas byte a byte com o JAR de referência da KR-016.4. V8 e os estáticos coincidem com as fontes.
- Prévia em [localhost:18166](http://localhost:18166/), com H2 volátil, cookie exclusivo e conta fictícia `demo.agenda` / `Demo-Ficticia-0165!`. Chrome em 1440 e 390 px confirmou os três escopos, a confirmação obrigatória e a preservação do histórico em uma ocorrência movida. Capturas e roteiro em `target/kr0165/`, fora do Git. Dispositivos físicos e leitores de tela seguem pendentes.
- Entrega disponível para aprovação de Gustavo. A branch segue com HEAD em `2e85373` e alterações locais.

- Retomada para corrigir a colisão relatada em edição individual. Branch e alterações anteriores conferidas com a exclusividade já confirmada nesta sessão.

- Correção validada. A busca pela data efetiva exclui a identidade original em edição. Salvar os mesmos valores evita criar uma exceção. A proteção contra colisões, a unicidade no banco e o bloqueio transacional permanecem ativos. O erro original não se reproduziu com a massa fictícia na prévia anterior.
- H2: 16 testes HTTP aprovados, sem falhas ou ignorados. O Chrome confirmou horário e duração na mesma data, salvamento sem mudanças, reedição após mover, retorno à data original, preservação do histórico e rejeição de colisão real.
- Prévia atualizada na porta 18166 com `target/kr0165/fix-build/target/kairos-0.1.0-SNAPSHOT.jar` (SHA-256 `E66C0EDE8BC18B9DE54D60BF6228E01303FF30C2D36063814C51AD0E78029F77`). Migrações e estáticos conferidos. Evidência visual em `target/kr0165/regressao-mesma-data.png`. Aguardando nova aprovação.

## Requisitos aprovados — Conclusão antecipada de tarefas e Menu Insights (KR-016.6 e KR-017)

- Exclusivamente consolidados na documentação (`docs/PRODUCT.md`, `docs/DESIGN_SYSTEM.md` e `docs/ROADMAP.md`), sem alteração de código de produção nesta etapa.
- Diagnóstico arquitetural da conclusão antecipada (`KR-016.6`, recomendada como entrega própria após o fechamento da `KR-016.4`): `TaskService` e `app.js` já permitem concluir tarefas em datas futuras preservando `scheduled_date` (enquanto `RoutineService` mantém o bloqueio para hábitos futuros), porém a entidade `task` ainda não persiste `completed_at` no estado atual. Adicionar `completed_at` anulável em `task` (preenchido ao entrar em `DONE` e limpo para `NULL` ao reabrir) permitirá derivar conclusões antecipadas, no prazo e atrasadas sem novos valores em `ActivityState`, impedindo dupla contabilização após reaberturas e servindo diretamente de base para os indicadores de tarefas do módulo **Insights**.
- Diretrizes do **Menu Insights (`KR-017`)**: filtros de semana, mês e 90 dias, taxa de conclusão, não realizadas, tarefas antecipadas, frequência de todos os motivos, ranking de dificuldades, padrões comportamentais e sugestões por regras Java locais sem APIs externas (preparando futuro assistente com IA e proteção de dados). Antes de iniciar a interface de Insights (superfícies `#242329`, destaque `#a78bfa`, positivo `#86efac`, atenção `#fdba74`), **solicitar a Gustavo o protótipo visual completo aprovado no ChatGPT**.

## Proposta planejada — KR-016.5 (Escopos de edição e reagendamento de hábitos)

- Separada da KR-016.4 por decisão arquitetural aprovada por Gustavo, unificando os três escopos de edição de hábitos recorrentes (*Apenas esta ocorrência*, *Esta e as próximas ocorrências* e *Todas as ocorrências*) com o planejamento do reagendamento no calendário e futura migração aditiva `V8` (não iniciada nesta sessão).
- Diretrizes de escopo e integridade para a futura `V8`:
  - Versionar atributos de programação nos trechos de `habit_schedule` (*Esta e as próximas* a partir da data `D`, sem reescrever datas `< D`, e *Todas as ocorrências*) e suportar overrides/exceções por ocorrência em `habit_occurrence` (*Apenas esta ocorrência*), mantendo o mesmo `habit.id`.
  - Preservar integralmente estados (`PENDING`, `DONE`, `MISSED`, `CANCELLED`), histórico `activity_state_change` (motivos e observações), anotações `activity_reflection`, registros passados desprogramados (`scheduled = false`), `streaks`, denominadores de `/api/progress`, bloqueio transacional (`PESSIMISTIC_WRITE`), rejeição `409` em colisões de data e isolamento `404` entre contas.

## KR-016.4 — Estados, motivos e histórico de atividades

- Início na branch `feat/kr0164-activity-history`, a partir de `148019f`, com árvore limpa e exclusividade de escrita confirmada por Gustavo.
- Checkpoint. V7 mantém o estado atual separado do histórico. Reabertura e correções registram eventos sem criar outra ocorrência. O menu contextual reúne as transições, a anotação opcional e a consulta individual.
- Recuperação inicial de testes: em `HabitRoutineHttpTest`, contas fictícias dedicadas (`habito.estados` e `habito.isolado`) isolaram os logins dos novos cenários sem alterar `LoginRateLimiter` nem configurações de segurança, preservando verificações de autenticação (`401`), CSRF (`403`), titularidade (`404`) e concorrência (`409`). `agenda.test.cjs` foi ampliado para nove testes (`9` aprovados, `0` falhas), cobrindo estados explícitos, atraso por data/horário e exclusão de atividades canceladas dos indicadores.
- Na validação humana, Gustavo aprovou 9 de 10 critérios funcionais e visuais, separou a edição de hábitos em três escopos para a futura `KR-016.5` (`V8`) e autorizou na KR-016.4 a correção de consistência em `RoutineService.progress`: a condição `upcoming` passou a excluir do denominador `scheduled` apenas ocorrências em horário futuro do dia atual em estado `PENDING` (mantendo `CANCELLED` excluído e contabilizando `DONE` e `MISSED` imediatamente, alinhado a `streaks` e aos indicadores diários da interface).
- Novo teste HTTP de regressão (`progressoEmHorarioFuturoDeHojeIncluiRealizadoENaoRealizadoEExcluiPendenteECancelado`, conta dedicada `habito.progresso`) validou `PENDING`, `MISSED`, `DONE`, `CANCELLED`, avanço de relógio após o horário programado e reabertura `MISSED -> PENDING`.
- Suítes completas reexecutadas e aprovadas em schemas limpos e isolados: Node (`9` executados, `9` aprovados, `0` falhas); Maven offline em H2 em memória (`42` executados, `41` aprovados, `0` falhas, `0` erros e `1` ignorado exclusivo de PostgreSQL); Maven offline em PostgreSQL 17.9 descartável (`127.0.0.1:54464`, database limpo `kr0164_pg_clean`, `42` executados, `42` aprovados, `0` falhas, `0` erros e `0` ignorados). O cluster PostgreSQL descartável (`PID 11148`) foi encerrado via `pg_ctl` após confirmação de identidade.
- JAR candidato reempacotado em `target/kr0164/build/target/kairos-0.1.0-SNAPSHOT.jar` (`SHA-256: BD4C494701CA3D989AEDA3E73EBD9301754163907D7A49951C04ED5A1D813B83`, `RoutineService.class` `SHA-256: 99C62F03100210D49F57B03389FC2B6B9C03F2C4168A184D2F3CF5663290D865`), com `123` entradas compiladas, os três arquivos estáticos e a migração `V7` conferidos por SHA-256 (`0` divergências) e `V1` a `V6` preservadas byte a byte em relação ao JAR instalado.
- Prévia isolada reiniciada em `http://localhost:18165/` (`PID 18560`, H2 em memória volátil, cookie `KAIROS_KR0164_DEMO`, conta fictícia `demo.atividades` / `Demo-Ficticia-0164!`) e revalidada no Chrome headless em `1440`, `390` e `320 px` sem erros de console ou estouro horizontal, incluindo a verificação ao vivo de `/api/progress` no dia atual para ocorrência futura marcada como `MISSED` e outra como `CANCELLED`. Cinco capturas atualizadas e `browser.mjs` em `target/kr0164/`, fora do Git.
- O dashboard agregado de motivos e a edição de hábitos em três escopos (`KR-016.5`) permanecem fora desta entrega. Dispositivos físicos e leitores de tela seguem pendentes.
- Gustavo aprovou a validação funcional da KR-016.4, confirmando manualmente a correção dos indicadores: `40% (2 de 5)` com ocorrência futura marcada como `MISSED` e `50% (2 de 4)` após reabertura para `PENDING` antes do horário programado. Documentação consolidada (`ARCHITECTURE.md`, `CHANGELOG.md`, `README.md`, `docs/PROJECT_STATUS.md`, `docs/ROADMAP.md` e `docs/HANDOFF.md`), preservando `KR-016.5`, `KR-016.6`, `KR-017` e o Design System aprovado de Insights. Código de produção idêntico ao validado no JAR candidato (`SHA-256: BD4C494701CA3D989AEDA3E73EBD9301754163907D7A49951C04ED5A1D813B83`). Instância pessoal preservada sem alterações; aguardando autorização explícita para commit, integração fast-forward na `main` e push.

## KR-016.3 — Menu contextual de atividades

- Início em `feat/kr0163-activity-menu`, a partir de `a22f83a`, com árvore limpa, `main` e `origin/main` locais na mesma revisão e exclusividade de escrita confirmada por Gustavo.
- Checkpoint de implementação. O diálogo usa os mesmos fluxos de conclusão e edição das tarefas e da rotina. A contagem no mês abre as atividades da data, inclusive na grade compacta, e as atividades sem horário aparecem na lista complementar do dia.
- Validação técnica. Sete testes Node e 13 testes HTTP com H2 em memória passaram, sem falhas ou testes ignorados. No Chrome headless, foram verificados os fluxos de dia, semana e mês em 1440, 390 e 320 px, incluindo teclado, fechamento externo, cancelamento e confirmação de exclusão, reagendamento e conclusão e reabertura por data sem alterar a recorrência.
- Gustavo aprovou a entrega funcional e visual. A prévia usa H2 volátil e cookie próprio. Capturas e roteiro de verificação no Chrome estão em `target/kr0163/`, fora do versionamento. Dispositivos físicos e leitores de tela seguem sem validação nesta sessão.
- A consolidação reaproveitou os 13 testes HTTP, os sete testes Node e os fluxos Chrome do frontend aprovado. A comparação do JAR candidato com o instalado verificou 345 entradas. Somente os três arquivos estáticos mudaram. V1 a V6, classes, dependências e configurações mantiveram os bytes. Como o backend ficou idêntico, a suíte completa em PostgreSQL foi dispensada. SHA-256 do candidato: `15C8B53FE461D3947035DDA9845C8DA414AAC63707420D5E5E0DCDC9FEB2BBCA`.
- Consolidação interrompida na inicialização isolada. O Hibernate recebeu `ZipException: invalid entry size` ao ler o JAR candidato. O JAR instalado manteve o SHA-256 anterior. A instância pessoal respondeu 200 na página inicial e no endpoint CSRF e 401 sem sessão em tarefas, hábitos e rotina. Commit, integração, push e atualização local continuam pendentes.
- Na retomada, o Maven 3.10.3 executou `mvn -o -DskipTests package` em uma cópia exclusiva de `pom.xml` e `src`, com Java 21. Antes do build, cada SQL da cópia foi comparado com o JAR instalado, normalizando somente CRLF/LF para a comparação. Confirmada a igualdade, os bytes publicados de V1 a V6 foram copiados para os recursos da cópia. O objetivo `spring-boot:repackage` gerou o executável diretamente.
- Para reproduzir, valide o JAR original com `jar --validate`, leia o inventário do executável com `jar tf` e compare os hashes de cada arquivo interno com o JAR anterior. Confira os estáticos contra as fontes revisadas. O executável segue o layout Spring Boot, com classes sob `BOOT-INF/classes`, que o validador de JAR convencional reporta como incompatível com o nome interno das classes. A leitura completa e a inicialização isolada testam o executável no layout correto.
- O empacotamento oficial preservou 302 dos 305 arquivos internos byte a byte, incluindo as seis migrações e as configurações. As três diferenças foram os estáticos aprovados. O JAR iniciou em H2 descartável, aplicou V1 a V6 e retornou 200 nas rotas públicas verificadas e 401 nas privadas sem sessão. SHA-256 `30897D73021B9C007B1D51AEC36DE83981CF98BAC9E7D960C345FFE1B5A89161`. A falha anterior estava na estrutura do arquivo após a atualização manual das entradas. O fluxo Maven/Spring Boot evita essa etapa.
- A implementação `b789f33` foi integrada por fast-forward e confirmada em `origin/main`. Após a troca local pelo launcher existente, foram conferidos o hash do JAR ativo e a correspondência dos três estáticos servidos com as fontes. A página inicial e o CSRF responderam 200. Tarefas, hábitos e rotina responderam 401 sem sessão. O JAR anterior foi preservado com o SHA-256 original em `target/kr0163/kairos-anterior-kr0163.jar`. A consolidação dispensou operações no banco pessoal.

## Consolidação da KR-016.2

- Gustavo aprovou funcional e visualmente a KR-016.2, a KR-016.2A e a KR-016.2B. A consolidação reutilizou as capturas registradas nas três entregas.
- Retomada em `feat/kr0162-calendar`, com base em `8f79bf7`. Os executáveis portáteis da KR-014 foram reutilizados para iniciar um cluster descartável independente em loopback na porta 54399.
- A suíte completa `mvn verify` no PostgreSQL 17.9 descartável aprovou 37 testes, sem falhas, erros ou ignorados. Sete testes JavaScript haviam passado na revisão imediatamente anterior. O cluster descartável foi encerrado.
- A pré-verificação do JAR mostrou que a migração V6 do candidato e a versão no JAR instalado diferem byte a byte, exclusivamente nos finais de linha. A consolidação parou nessa verificação, antes de commit, integração, push ou substituição do JAR. A instância respondeu HTTP 200 na checagem anterior à tentativa.
- Na retomada, o checkout Windows fornecia a V6 com sete finais CRLF, enquanto o JAR instalado usava LF. O reempacotamento em cópia isolada preservou os bytes das seis migrações instaladas. A conferência de V1 a V6 passou. A verificação seguinte encontrou uma divergência de oito finais CRLF em `application-hosting.properties`, com conteúdo idêntico quando comparado com a mesma convenção de finais de linha. A operação parou antes da validação do novo JAR em execução e da publicação.
- Com a diferença de finais de linha aceita, foram comparadas 305 entradas do JAR. V1 a V6, dependências e demais binários inalterados mantiveram os bytes. A classe interna `RoutineService.HabitDay` mudou apenas nos números de linha de depuração. Os arquivos estáticos conferem com as fontes revisadas. No PostgreSQL descartável já migrado, o JAR validou a V6 existente e respondeu HTTP 200 na página inicial e no endpoint CSRF e 401 na rotina por intervalo sem sessão. Os processos temporários foram encerrados.
- JAR validado com SHA-256 `5A1A19AA1DDF99C98CF7ED86EA5A745598C9BAA422FCED3BCDB0798073A24D9A`. Em manutenção futura, padronizar finais de linha dos recursos textuais no Git e conferir no empacotamento a preservação dos bytes das migrações publicadas.

## KR-016.2B — Espaço da Visão Geral

- Início em `feat/kr0162-calendar`, com as alterações do calendário preservadas e a exclusividade já confirmada para a entrega.
- O calendário ocupa a largura da Visão Geral nas três visualizações e usa o espaço liberado pelo menu recolhido. Hidratação e Progresso de hoje ficam acima da grade. O progresso se refere ao dia atual, e a hidratação acompanha a data selecionada. O módulo Tarefas mantém o acesso às tarefas sem data e sem horário.
- Validação concluída. Um teste Node focal passou. O Chrome headless verificou as três visualizações em 1440 e 390 px, a expansão com o menu recolhido em desktop, a escala de 96 px por hora, o registro de +100 ml, o acesso ao módulo Hidratação e a abertura para edição de uma tarefa sem data ou horário. Capturas em `target/kr0162b/`. Prévia fictícia em `http://localhost:18162/`, aguardando aprovação visual.

## KR-016.2A — Escala temporal do calendário

- Início em `feat/kr0162-calendar`, com as alterações locais da KR-016.2 preservadas e a exclusividade já confirmada para a entrega do calendário. Escopo de correção nas grades diária e semanal, com validação na prévia fictícia.
- Checkpoint. A escala de 96 px por hora deixou os intervalos 06:00–06:15, 06:15–06:35 e 06:35–07:00 com 24, 32 e 40 px e sem sobreposição. A grade marca os quartos de hora e os cartões compactos preservam o acesso ao diálogo existente. As atividades com menos de 24 px também aparecem em uma seção com botões maiores.
- Validação concluída. Três testes Node passaram. O Chrome headless conferiu sete geometrias em cada combinação de dia e semana a 1440 e 390 px, incluindo início às 07:07, simultaneidade, fim do dia, marca sem duração e abertura por teclado. Dispositivos físicos e leitores de tela permanecem pendentes.
- Prévia fictícia atualizada em `http://localhost:18162/`. Capturas das duas grades em `target/kr0162a/`. Ajuste local aguardando aprovação visual de Gustavo. O roadmap registra as próximas entregas.

## KR-016.2 — Calendário integrado

- Início em `feat/kr0162-calendar`, a partir de `8f79bf7`, com árvore limpa e referência da `main` confirmada no GitHub. Gustavo confirmou a exclusividade de escrita.
- Checkpoint. A agenda diária permanece na tela inicial. Semana e mês compartilham os filtros e o formulário rápido da agenda. As ações de ocorrência incluem a data do bloco. `GET /api/routine/range` reutiliza o cálculo em lote da rotina por titular e responde para até 42 dias.
- Verificação técnica. Os cinco testes Node e um teste HTTP focal em H2 passaram. O teste HTTP cobriu autenticação, isolamento por conta, ocorrência concluída, recorrência semanal, dias vazios, intervalo inválido e recorte da janela. O Chrome headless validou navegação, filtros, sobreposição, cadastro rápido, edição, conclusão e reabertura de tarefas e hábitos, retorno a Hoje e limpeza do calendário ao sair.
- Prévia isolada em `http://localhost:18162/`, com cookie exclusivo e H2 em memória. As capturas de dia, semana e mês em 1440 px e 390 px estão em `target/kr0162/`, fora do Git. O Chrome validou ausência de estouro horizontal da página também em 320 e 768 px. No celular, a semana rola dentro do painel e o mês mostra contagens com acesso à agenda diária. Dispositivos físicos e leitores de tela permanecem pendentes.
- Entrega técnica pronta para aprovação de Gustavo. O histórico futuro e o painel contextual seguem no roadmap. A sessão não realizou commit, merge, push ou atualização da instância de uso pessoal.

## KR-016.1 — Agenda diária híbrida

- Início em `feat/kr016-daily-planner`, a partir de `5ffcc5d`, com árvore limpa e `main` conferida no GitHub. Gustavo confirmou a exclusividade de escrita. A KR-015 permanece suspensa.
- Escopo: tela Hoje e documentação pertinente, com validação em loopback e dados fictícios. A aprovação visual antecede qualquer commit ou atualização da instância pessoal.
- Checkpoint de implementação: linha do tempo, painel lateral e ações da atividade na interface estática. O formulário de tarefas e os contratos das APIs foram reaproveitados.
- Validação técnica concluída em cópia isolada. Maven offline com H2 em memória teve 35 testes aprovados, sem falhas ou erros. Um teste exclusivo de PostgreSQL foi ignorado. Node teve quatro testes aprovados, incluindo sobreposição, fim do dia e classificação de estados.
- Chrome headless em 320, 390, 768 e 1440 px, sem estouro horizontal nos cenários verificados. Validou a proporção dos blocos, a hora atual, o cadastro às 13h30, a edição, o reagendamento entre dias, a conclusão e reabertura de tarefa e hábito, o acesso ao editor da série, o registro rápido de água, a navegação por datas e o logout.
- Prévia em `http://localhost:18136/` com H2 volátil e cookie exclusivo. A conta de demonstração e o processo fazem parte do ambiente descartável. Capturas em `target/kr016/`, fora do Git. Dispositivos físicos e leitores de tela seguem sem validação. Em sobreposições densas a grade pode rolar horizontalmente dentro do próprio painel.
- Gustavo aprovou funcional e visualmente a entrega em 22/12/2026 e autorizou a integração por fast-forward, o push da `main` e a atualização local.
- Revisão final de privacidade: o logout agora descarta também o conteúdo do diálogo de atividade. Os quatro testes Node e a regressão no Chrome passaram após o ajuste, incluindo uma verificação de remoção do conteúdo após sair. As evidências do Maven em H2 foram reaproveitadas.
- JAR executável gerado offline em `target/kr016/build/target/kairos-0.1.0-SNAPSHOT.jar`. A leitura do arquivo, o carregador, a classe de entrada e os três recursos estáticos foram conferidos. As 193 entradas de backend, configuração, migrações e bibliotecas comparadas coincidem byte a byte com o JAR da KR-014.3. SHA-256 `20EB20D63191ED27132B384F06917AA7A2A6A2136944CD7E68552FE6B50BDC7D`.
- O commit `dbf2192` foi integrado por fast-forward e confirmado em `origin/main`. Na instância pessoal, somente o JAR foi substituído. A cópia do artefato anterior foi guardada em `target/kr016/kairos-anterior.jar` e conferida por SHA-256.
- Em `http://127.0.0.1:8080`, a página inicial e os recursos estáticos responderam HTTP 200 e coincidiram por SHA-256 com as fontes. O endpoint de CSRF respondeu 200, e tarefas, rotina e hidratação responderam 401 sem sessão. A verificação foi feita sem consultar a base pessoal nem ler credenciais.

## KR-014.3 — Validação integrada e publicação

- Início em `7cc6eae`, na branch `fix/kr014-security-and-quality`. Exclusividade desta sessão já confirmada e árvore de trabalho limpa na abertura. `git fsck --full --strict --no-dangling` aprovado.
- Reaproveitadas as suítes da KR-014.2B, que incluem a regressão da KR-014.2A. O código das duas cópias validadas coincide byte a byte com a revisão. H2 teve 35 aprovações e um teste exclusivo de PostgreSQL ignorado. PostgreSQL teve 36 aprovações. Os testes JavaScript passaram novamente nos dois fusos. O SHA-256 do JAR coincide com o da KR-014.2B.
- Ensaio integrado em PostgreSQL 17.9 exclusivamente fictício. O backup frio foi restaurado e 1.041 arquivos conferidos por SHA-256. O JAR aplicou V6 à cópia V5, preservou os 13 registros de progresso e respondeu 200 na página inicial e 401 na rota privada. O hash do backup foi reconferido e a cópia foi encerrada.
- A revisão dos 32 arquivos alterados desde `c7d86bf` não encontrou arquivos privados ou os padrões de credenciais examinados. O JAR integra 79 dependências e inclui o perfil `hosting` e a V6.
- Gustavo confirmou o SHA-256 do JAR, a restauração verificada do backup privado e a V6 aplicada na cópia restaurada e no ambiente pessoal. Após a retomada limitada à inicialização, confirmou HTTP 200 na página inicial e no endpoint CSRF e 401 na rota privada sem sessão. As confirmações do ambiente pessoal foram relatadas pelo operador.
- O roteiro inicial e o roteiro de retomada ficam fora do Git. O diagnóstico de metadados reconheceu V5 e V6 em bases fictícias. A primeira chamada do launcher marcou falha antes de testar a disponibilidade. A retomada conferiu a V6 e o HTTP sem repetir o backup ou a migração da cópia.
- KR-015 requer validar TLS e renovação, acesso ao backend restrito à borda, limites de login atrás do proxy, monitoramento sem informações sensíveis e recuperação no RPO e RTO acordados. As medições locais cobriram HTTP em loopback. [Operação segura](SECURITY_OPERATIONS.md)

## KR-014.2B — Qualidade e desempenho

- Início na branch `fix/kr014-security-and-quality`, com árvore limpa em `419bab1` e exclusividade confirmada nesta sessão. Escopo M1 a M5 e B1 a B2. Testes e medições usam somente dados fictícios.
- Checkpoint de implementação. Semana calculada em datas de calendário. Histórico explícito sem corte em 60 períodos, com registros restritos ao intervalo. Conclusão de metas compara valores exatos. O PostgreSQL observou o vínculo concorrente aguardando a edição e rejeitou a nova unidade incompatível sem gravar exercício ou progresso.
- A agenda passou de 9 para 2 chamadas de dados iniciais. Ensaio com dois JARs em loopback, mesmo PostgreSQL descartável com 200 tarefas e 500 exercícios adicionados, três aquecimentos e cinco medições por versão. Os corpos passaram de 342.361 para 92.642 bytes e a mediana HTTP passou de 61,0 para 22,7 ms. Os dois JARs retornaram as mesmas 200 tarefas. A medição cobre as chamadas em paralelo, sem tempo de login, rede externa ou renderização do navegador. Saída local em `target/kr014b-build/http-benchmark.txt`.
- Índices V6. Em PostgreSQL com 8.000 linhas fictícias por tabela de vigência, o catálogo confirmou as mesmas chaves e 270.336 bytes para cada índice duplicado. `EXPLAIN (ANALYZE, BUFFERS)` confirmou que as consultas de última vigência continuaram com varredura regressiva, usando os índices das restrições únicas após a remoção. As restrições originais de identidade do vínculo permanecem, e a V6 rejeita incoerência entre origem e presença do exercício. Impor titularidade no banco exigiria redundância ou gatilho. A validação transacional por titular permanece na aplicação.
- Validação técnica. H2 aprovou 35 testes e pulou o teste exclusivo de PostgreSQL. PostgreSQL 17.9 descartável aprovou 36 testes. Sem falhas ou erros em ambas as suítes. Dois testes Node passaram em cada fuso testado (`America/Sao_Paulo` e `Pacific/Auckland`). A passagem V5–V6 preservou os dois registros fictícios de teste em um esquema isolado. Os processos descartáveis foram encerrados.
- JAR em `target/kr014b-build/target/kairos-0.1.0-SNAPSHOT.jar`, SHA-256 `99b53c6a9a66bf9f398432aeda50993b35b01d742b33c439aa97e448c624478c`. As correções de segurança da KR-014.2A foram preservadas e sua suíte integrou a regressão.
- A V6 deve ser precedida por verificação de vínculos existentes e janela de manutenção antes de atingir um ambiente persistente. A agenda ainda transfere a lista completa de tarefas. O ensaio não mediu perfis muito maiores nem renderização visual.

## KR-014.2A — Correções de segurança

- Início em 21/12/2026. Gustavo confirmou a exclusividade de escrita. A árvore estava limpa, a `main` local coincidia com a referência consultada no GitHub (`c7d86bf`) e a branch `fix/kr014-security-and-quality` foi criada dessa base.
- Escopo autorizado pelos itens A1 a A4 da solicitação. O relatório integral da KR-014.1 não consta na base versionada consultada.
- Checkpoint de implementação. Perfil `hosting` com TLS e cookie seguro. HTTP restrito ao loopback. Login com cotas temporárias por origem, por nome de login entre origens e pelo par dos dois, além do limite simultâneo. Troca administrativa de senha reutiliza o terminal de provisionamento. [Operação segura](SECURITY_OPERATIONS.md)
- Validação técnica com dados fictícios. Maven 3.10.3 do cache executado offline em cópia isolada. H2 em memória e PostgreSQL 17.9 descartável passaram com 33 testes em cada ambiente, sem falhas, erros ou ignorados. Flyway aplicou V1 a V5. Após reiniciar o JAR no ambiente descartável, o mesmo cookie que retornara 200 passou a retornar 401. O cluster de teste foi encerrado.
- O JAR fica em `target/kr014-build/target/kairos-0.1.0-SNAPSHOT.jar`. SHA-256 `2699d094fcac2b184cf5c540cca008f0bafd00c3475cb16d02809252922a06c7`. Consulta OSV sem alertas para 79 versões empacotadas. [Inventário e limites da verificação](KR-014.2A-DEPENDENCIES.md)
- Revisão técnica local concluída. A inspeção de 116 entradas da aplicação no JAR não encontrou arquivos sensíveis ou marcadores de credenciais examinados. Os quatro logs do ensaio de reinício não continham os marcadores conferidos de login, cookie ou CSRF. O build H2 emitiu um aviso sobre a matriz de versões verificadas pelo Flyway.
- Pendências de futura hospedagem incluem validação da borda, limites em redes compartilhadas, certificados, monitoramento e ensaio de recuperação. A troca interativa pelo terminal ficou documentada. O teste por HTTPS verificou a troca no serviço e os resultados de login com as duas senhas.

## KR-009.1 — MVP web

- Início em 21/12/2026. Gustavo confirmou a exclusividade de escrita no projeto. A branch de trabalho é `feat/kr009-web-mvp`, criada a partir de `d83de75`.
- O checkpoint `2df61aa` preserva a renomeação de TIKADO para KAIROS, o protótipo de console e as alterações documentais que já estavam no workspace.
- Referência técnica consultada pelo conector GitHub em leitura. A implementação web começa em `src/main`. O protótipo permanece em `src/br`.

### Checkpoint de implementação

- Monólito modular com conta provisionada pelo terminal, sessão, CSRF, limitação de login, dados isolados por conta, API REST e interface web.
- Spring Boot 4.2.1 com compilação Java 21. Maven Wrapper Apache 3.3.4, distribuição 3.10.3 com checksum fixado.
- Proveniência do reaproveitamento em [ARCHITECTURE.md](../ARCHITECTURE.md). As migrações, o tratamento de erros e os testes do KAIROS têm implementação própria. A leitura desses artefatos no FinanceControl ficou sem confirmação.

### Evidências e continuidade

- Maven `test` com H2 e `verify` com PostgreSQL 17.9 portátil. Em cada rodada, 7 testes passaram, com 0 falhas, 0 erros e 0 ignorados. Flyway aplicou a V1, e o Maven produziu `target/kairos-0.1.0-SNAPSHOT.jar`.
- O JAR provisionou uma conta fictícia em terminal interativo. O Chrome headless validou login, cadastro de tarefa, edição, conclusão, reabertura, exclusão e logout. Login e painel ficaram sem rolagem horizontal em 320, 390, 768 e 1440 px. Um novo processo do JAR recuperou a conta e a tarefa após o reinício. A verificação HTTP confirmou 429 com `Retry-After` após dez requisições de login na mesma janela.
- A árvore Maven listou 85 dependências de runtime e compilação. A consulta a essas versões na OSV retornou zero alertas. O Flyway emitiu aviso sobre a versão H2 da suíte. O PostgreSQL portátil 18.3 falhou no bootstrap no Windows, e o 17.9 foi usado para verificação.
- Implementação e validação técnica local entregues para revisão de Gustavo. Uso pessoal a validar com banco dedicado. Operação em produção, TLS e recuperação de dados ficam pendentes. O alvo de 31/12/2026 permanece condicionado à aceitação.
- O único commit local autorizado ficou reservado ao checkpoint do protótipo. O diff web segue no workspace da branch `feat/kr009-web-mvp` para revisão.

## Validação funcional local

- Início na mesma branch e com o diff do MVP preservado. A preparação usa o JAR já verificado e o PostgreSQL 17.9 portátil que estava disponível no workspace. Os dados da validação terão um cluster próprio em `data/kairos-local`, fora do índice Git.
- Preparação concluída em 21/12/2026. Cluster exclusivo com checksums, autenticação SCRAM e papéis separados para administração e aplicação. O banco `kairos_local` escuta em `127.0.0.1:54329`. A ACL do diretório restringe o acesso à conta Windows responsável e ao sistema. Os segredos gerados para o banco ficam protegidos via DPAPI.
- Aplicação em `http://127.0.0.1:8080`. Flyway aplicou a V1, página inicial e endpoint de CSRF retornaram HTTP 200 e a API sem sessão retornou 401. Ambos os processos foram verificados em loopback.
- Gustavo pode executar `.\data\kairos-local\kairos.cmd provision` em um PowerShell interativo na raiz do projeto e digitar a senha da conta sem eco. A conta pessoal e a validação do fluxo autenticado neste banco estão pendentes. Após encerrar os processos ou reiniciar o computador, execute `.\data\kairos-local\kairos.cmd` pela mesma conta Windows para iniciar o ambiente.

## Consolidação da KR-009

- Gustavo informou a aceitação funcional inicial do MVP. A consolidação começou na branch `feat/kr009-web-mvp`, a partir do checkpoint `2df61aa`, com o índice limpo e o trabalho anterior preservado.
- A revisão declarou POST no formulário de login, alinhou os limites de entrada no login e no provisionamento e rejeitou duração fracionária e caractere NUL em tarefas. O `.gitignore` passou a cobrir arquivos locais adicionais de credenciais e backups.
- Em cópia isolada do candidato, Maven offline `verify` com H2 e `test` com PostgreSQL 17.9 descartável tiveram 7 aprovações cada, sem falhas, erros ou testes ignorados. Flyway aplicou a V1 nos dois bancos. O JAR da revisão foi empacotado na cópia isolada e o PostgreSQL de teste foi encerrado.
- A aceitação inicial encerra a validação funcional desta etapa. HTTPS, monitoramento e verificação de backup e restauração permanecem pendentes para operação fora do ambiente local.
- A KR-009 foi concluída e publicada na branch `main` no commit `17a4fbd`.

## KR-010 — Hábitos e rotinas recorrentes

- Início realizado por Claude Sonnet 5.5 na branch `feat/kr010-habits-and-routines` (a partir de `17a4fbd`), com interrupção por limite de uso após a criação da migração `V2__habits_and_routines.sql`, `TimeConfig.java`, pacote `br.com.kairos.habit` e ajuste em `ApiErrors.java`.
- Continuidade retomada em 21/12/2026 com exclusividade de escrita confirmada por Gustavo, aproveitando integralmente os arquivos já criados.
- Correções aplicadas no backend:
  - Linha do tempo de recorrência em `HabitService` corrigida para hábitos com `startDate` futura (`effectiveFrom = max(today, startDate)`, limpeza de trechos futuros obsoletos e redefinição coerente ao alterar `startDate` antes do início), garantindo que alterações, pausas, retomadas e arquivamentos valham desde a primeira ocorrência aplicável sem afetar histórico passado.
  - Contrato da frequência `DAILY` padronizado entre saída (`Habit.view()` devolve `weekdays: []`) e entrada (`HabitInput` aceita lista vazia ou nula), eliminando incompatibilidade em round-trip de edição.
  - Remoção de método não utilizado em `HabitScheduleRepository`.
- Frontend implementado em `index.html`, `app.css` e `app.js` com navegação responsiva **Hoje**, **Tarefas** e **Hábitos**, seletor de data para consulta de dias anteriores/futuros, estados `Realizado`/`Pendente`/`Não realizado`, formulário completo de hábitos com categoria personalizável e frequência diária/semanal, painel de histórico individual com correção de ocorrências passadas válidas (inclusive após arquivamento) e integração visual com tarefas pendentes, preservando a KR-009 e o uso exclusivo de `textContent`.
- Validação automatizada:
  - Maven `verify` em H2: 14 testes executados, 0 falhas, 0 erros, 0 ignorados; JAR `target/kairos-0.1.0-SNAPSHOT.jar` empacotado.
  - Maven `test` em PostgreSQL 17.9 dedicado e descartável (`127.0.0.1:54399`): 14 testes executados, 0 falhas, 0 erros, 0 ignorados; Flyway aplicou `V1` e `V2` e Hibernate validou os mapeamentos.
- Backup privado e atualização local:
  - Backup frio consistente do cluster `data/kairos-local/cluster` gerado antes da `V2` em `data/kairos-local/backups/cluster-pre-kr010-20261221-042118.zip` (7.120.654 bytes, 1.301 entradas, SHA-256 registrado em arquivo `.sha256` fora do Git).
  - Integridade validada por inspeção do arquivo ZIP e inicialização bem-sucedida de PostgreSQL 17.9 em cópia temporária isolada, encerrada e removida após a verificação.
  - Aplicação atualizada iniciada em `http://127.0.0.1:8080` via `.\data\kairos-local\kairos.cmd`; Flyway aplicou a migração `V2__habits_and_routines.sql` em `kairos_local` preservando contas e tarefas existentes. Endpoints públicos retornaram HTTP 200 e rotas protegidas (`/api/tasks`, `/api/habits`, `/api/routine`) retornaram HTTP 401 sem sessão.
- Observação operacional: o arquivo residual `.git/next-index-18172.lock` (de `18/12/2026 03:15`) foi preservado sem remoção por não interferir nas operações do Git.
- Próxima etapa recomendada: validação funcional por Gustavo em `http://127.0.0.1:8080`, revisão da branch `feat/kr010-habits-and-routines` para posterior merge na `main` (quando autorizado) e preparação da **KR-011** (metas, hidratação e exercícios).

## Finalização da KR-010

- Gustavo informou a aceitação funcional inicial da KR-010. Consolidação executada na branch `feat/kr010-habits-and-routines` a partir de `99b7c96`, com árvore limpa e ausência de edição concorrente confirmada.
- Verificação da preservação de ocorrências até o dia atual identificou e corrigiu divergências em `HabitService`:
  - Alterações de recorrência (`PUT /api/habits/{id}`), pausas (`POST /api/habits/{id}/pause`) e arquivamentos (`POST /api/habits/{id}/archive`) em hábitos já iniciados (`startDate <= today`) passaram a entrar em vigor em `today.plusDays(1)` (com remoção de trecho redundante quando aplicável), preservando integralmente as ocorrências programadas ou registradas até o dia atual (`<= today`).
  - A retomada (`POST /api/habits/{id}/resume`) ativa imediatamente em `today` quando o dia atual estava pausado, ou em `today.plusDays(1)` caso cancele uma pausa agendada no mesmo dia; hábitos com início futuro mantêm vigência desde `startDate`.
  - O avanço de `startDate` passou a bloquear (`409 Conflict`) datas posteriores a qualquer ocorrência programada ou realizada até `today` (protegendo também ocorrências `MISSED` e `PENDING`, e não apenas `DONE`).
- Testes de regressão atualizados em `HabitRoutineHttpTest` e `ScheduleRuleTest`:
  - `.\mvnw.cmd verify` em H2: 16 testes executados, 0 falhas, 0 erros e 0 ignorados; `target/kairos-0.1.0-SNAPSHOT.jar` reempacotado.
  - `.\mvnw.cmd test` em PostgreSQL 17.9 descartável (`127.0.0.1:54399`): 16 testes executados, 0 falhas, 0 erros e 0 ignorados (cluster de teste encerrado e removido ao final).
- Aplicação local reiniciada via `.\data\kairos-local\kairos.cmd` com o JAR atualizado, conectada ao cluster existente `kairos_local` (`127.0.0.1:54329`) preservando integralmente os dados existentes; verificada em `http://127.0.0.1:8080` (`/` e `/api/auth/csrf` HTTP 200; `/api/habits` e `/api/routine` HTTP 401 sem sessão).
- Feedback de Gustavo registrado no planejamento da **KR-013** (`docs/ROADMAP.md`, `docs/PRODUCT.md`, `docs/PROJECT_STATUS.md` e `README.md`): tema escuro com fundo preto, superfícies em tons escuros e roxos, identidade moderna e melhoria significativa da organização das informações e da experiência do usuário. Nenhum redesign foi implementado nesta etapa.
- Próxima etapa recomendada: iniciar a **KR-011** (metas, hidratação e exercícios) a partir da `main` atualizada.

## KR-011 — Metas, hidratação e exercícios

- Retomada em 21/12/2026 na branch `feat/kr011-goals-and-tracking`, a partir de `fbabcb6`, com exclusividade de escrita confirmada por Gustavo. A implementação existente foi preservada para revisão e validação final.
- Checkpoint inicial. Os relatórios Surefire disponíveis registram 24 aprovações em PostgreSQL de testes, sem falhas, erros ou testes ignorados. O Flyway aplicou a V3 nesse ambiente. A verificação do banco de uso pessoal é independente.
- H2 em memória revalidado com `mvnw.cmd test -o`, pois os relatórios disponíveis eram da execução em PostgreSQL. Foram 24 aprovações, sem falhas, erros ou ignorados. A suíte cobre as três áreas novas e regressões de autenticação, tarefas, hábitos e rotina.
- JAR existente conferido. Os três serviços estão empacotados e os arquivos estáticos e a migração V3 coincidem com os arquivos-fonte. A sintaxe do JavaScript passou em `node --check`, e todas as referências estáticas a IDs da página foram resolvidas.
- O log local registra validação das três migrações, aplicação da V3 em `kairos_local`, inicialização do JPA com `ddl-auto=validate` e subida do Tomcat. Nenhum marcador de página inválida, falha de checksum ou `PANIC` apareceu no log PostgreSQL consultado. Essa evidência confirma a integridade operacional do esquema na inicialização. O banco de uso pessoal estava indisponível para consulta direta durante a retomada, e a verificação não incluiu leitura de registros nem checagem física de páginas.
- Existência do ZIP privado pré-V3 e do manifesto de checksum confirmada pelos metadados. A verificação prévia do backup e o HTTP 200 foram reportados. O conteúdo do backup permaneceu fechado durante a retomada.
- Revisão do escopo de commit concluída. Os dados de teste são fictícios, e o candidato contém apenas código, migração, testes e documentação. A validação técnica foi concluída na branch da entrega, com revisão funcional autenticada disponível para Gustavo.

## KR-012.1 — Dashboard, histórico e indicadores

- Início em 21/12/2026. Gustavo confirmou a exclusividade de escrita. Branch `feat/kr012-dashboard-and-progress` criada a partir de `07c818a`, confirmado na main local e remota. A verificação de integridade do Git não apontou corrupção.

### Checkpoint de implementação

- Hoje mostra tarefas pelo estado atual, realização dos hábitos, hidratação, metas ativas, exercícios da semana de segunda a domingo e a agenda. Tarefas com horário aparecem na agenda sem data, conforme o modelo disponível.
- Progresso lê os módulos existentes por conta. A consulta usa 7 ou 30 dias até hoje ou intervalo de até 366 dias contido nos últimos 730 dias. O calendário e os gráficos usam HTML e CSS.
- O cálculo dos hábitos usa a recorrência vigente em cada data e exclui horários futuros do dia atual da taxa histórica até que ocorram ou o hábito seja realizado. Realizações preservadas fora da programação são exibidas separadamente. Hidratação usa a meta vigente em cada dia. Metas quantitativas preservam a periodicidade e acumulam até o fim do filtro, incluindo o início de um período que começou antes dele.
- Tarefas guardam apenas o estado atual. O histórico fica explicitamente indisponível. A entrega usa o esquema existente, com as migrações V1 a V3.

### Evidências e pendências

- H2 em memória com 26 testes aprovados, sem falhas, erros ou ignorados. Os novos testes cobrem filtros, limite de intervalo, fuso, ausência de atividade, recorrência, valores históricos e isolamento entre contas.
- JAR executável empacotado offline em `target/kr012-package/target/kairos-0.1.0-SNAPSHOT-kr012.jar`. O empacotamento padrão falhou ao renomear o JAR em `target`. A compilação isolada gerou um artefato com classificador, sem alterar o POM versionado. HTML, CSS e JavaScript no JAR conferidos por hash contra as fontes.
- Prévia em `http://127.0.0.1:8081` com H2 dedicado e dados fictícios. HTTP 200 na página inicial, 401 no Progresso sem sessão e validação autenticada de inclusão, agenda e consolidação por HTTP. O PostgreSQL de uso pessoal ficou fora dessa operação.
- A verificação visual ficou pendente porque o host de automação do navegador estava indisponível.

### Retomada da validação técnica

- PostgreSQL portátil 17.9 localizado na pasta de runtime do KAIROS. Suíte com 26 testes aprovados, sem falhas, erros ou ignorados. Flyway aplicou V1 a V3 em cluster descartável e o processo foi encerrado ao fim da execução. Banco pessoal fora do teste.
- A falha de empacotamento padrão foi reproduzida no diretório `target` do projeto. O Windows retornou erro de compartilhamento 32 para o JAR, e o Restart Manager identificou um processo OpenJDK usando o arquivo. O processo foi preservado.
- Empacotamento padrão offline com o POM original em diretório isolado concluído com sucesso. JAR executável em `target/kr012-stock-b72da8d8-328e-4a19-9bd4-3e7f2a98a246/target/kairos-0.1.0-SNAPSHOT.jar`, verificado pelo carregador do Spring Boot e pela correspondência dos arquivos estáticos. A prévia em `127.0.0.1:8081` voltou a responder HTTP 200 na retomada.
- Validação técnica concluída. O candidato à gravação local contém código, testes fictícios e documentação. Revisão do diff sem segredos ou dados pessoais identificados.

## KR-012.2 — Sequências e anotações

- Início na branch `feat/kr012-dashboard-and-progress`, a partir de `310364d`, com árvore limpa e exclusividade de escrita confirmada por Gustavo.

### Checkpoint de implementação

- Sequências derivadas da recorrência dos hábitos, da periodicidade e dos alvos vigentes das metas, e das metas diárias de hidratação. A API recalcula a cada consulta após mudanças nos registros.
- V4 aditiva para anotações com motivo e detalhes opcionais. O vínculo usa a conta, atividade e data ou início de período. Anotações existentes continuam consultáveis após correções. Tarefas seguem sem histórico de realização.
- Indicadores e anotações incorporados aos históricos existentes. O feedback sobre a complexidade dos indicadores foi incorporado ao planejamento da KR-013.

### Evidências da entrega

- H2 em memória e PostgreSQL portátil 17.9 descartável com 27 testes aprovados em cada ambiente, sem falhas, erros ou ignorados. A V4 foi aplicada nos ambientes isolados, e o cluster PostgreSQL de teste foi encerrado.
- JAR executável em `target/kr0122-h2/target/kairos-0.1.0-SNAPSHOT.jar`. Prévia em `http://127.0.0.1:8082` com banco H2 exclusivo e dados fictícios. HTTP 200 para a interface, 401 sem sessão e validação autenticada de criação, consulta, edição, exclusão e recálculo após correção. Sintaxe JavaScript e referências estáticas da interface conferidas.
- Banco pessoal preservado. A revisão visual e a simplificação dos indicadores permanecem no escopo da KR-013.

## Aceitação inicial e finalização da KR-012

- Gustavo registrou a aceitação funcional inicial e confirmou exclusividade de escrita. A finalização começou em d85abe6, com a árvore limpa, integridade do Git verificada e a main local e remota coincidentes em 07c818a.
- A checagem anterior à atualização retornou HTTP 500 na página inicial e no JavaScript da porta 8080. O endpoint de CSRF retornou 200 e o de rotina retornou 401 sem sessão. O arquivo esperado pelo script local é um JAR sem a estrutura executável do Spring Boot. O JAR isolado da KR-012.2 é executável e contém a V4.
- A validação do cluster pessoal foi interrompida porque o executável pg_controldata não estava disponível no PostgreSQL portátil. O pg_ctl havia reportado o cluster parado. Nenhum backup novo foi declarado verificado, e a V4 não foi aplicada ao banco pessoal.
- A revisão dos commits 310364d e d85abe6 não identificou informações sensíveis. A integração e a publicação foram interrompidas antes de alterar a main.

### Retomada e validação local

- O cluster pessoal estava parado. O PID residual não correspondia a nenhum processo e a porta do banco estava livre. Foi criado um backup frio em armazenamento privado, com SHA-256 registrado junto ao ZIP. Os 1.333 arquivos restaurados foram comparados por hash com a origem.
- O PostgreSQL 17.9 iniciou a cópia restaurada em diretório e porta de loopback independentes, confirmou disponibilidade e foi encerrado. O SHA-256 do ZIP foi reconferido após o teste de recuperação.
- O JAR isolado de `d85abe6` foi comparado ao código atual e ao hash do build aprovado. Substituiu o JAR inválido na instância principal, com preservação do artefato anterior e das configurações privadas.
- Em `http://127.0.0.1:8080`, o Flyway validou as quatro migrações e aplicou a V4 no banco pessoal. O Hibernate validou o mapeamento do esquema na inicialização. Página inicial, CSS, JavaScript e CSRF responderam HTTP 200. Os endpoints protegidos consultados retornaram HTTP 401 sem sessão. O JavaScript servido coincidiu com a fonte por hash.
- A aceitação funcional inicial e as evidências técnicas anteriores sustentam a finalização da KR-012. A simplificação dos indicadores permanece planejada na KR-013.

## KR-013.1 — Design System e estrutura visual

- Base local e remota eebf646, exclusividade confirmada. Branch feat/kr013-ui-redesign. Alterações restritas aos três arquivos estáticos e à documentação.
- Prévia Spring Boot em http://localhost:18131/ com H2 volátil e conta fictícia. Usar localhost para separar os cookies da instância pessoal em 127.0.0.1. O processo e as capturas em target/kr13 são temporários e ficam fora do Git.
- Validação local com Node e Chrome headless. Oito destinos em 1440, 768, 390 e 320 px sem estouro horizontal, login inválido e válido, saída, recolhimento no desktop, criação de tarefa e registro rápido de água. As setas mantêm o seletor de data compacto em 320 px.
- Suíte Maven offline em H2 com 27 testes aprovados. Sem rodada PostgreSQL nesta etapa. Pendentes validação em dispositivos físicos, leitor de tela e refinamento dos módulos e indicadores na KR-013.2.

## KR-013.2 — Agenda diária

- Base 3ebc673 na mesma branch. V5 opcional, sem preenchimento retroativo. A edição de hábito abre o cadastro da série, enquanto a realização e a reabertura operam na data selecionada.
- 28 testes aprovados em H2 e 28 em PostgreSQL 17.9 descartável, sem erros, falhas ou ignorados. Cluster encerrado. Teste adicional Flyway em H2 de V4 para V5 preservou titular, ID, título, notas, horário, duração, conclusão e versão, com data nula.
- Chrome headless com dados fictícios em 1440, 768, 390 e 320 px. Cadastro por horário, edição, reagendamento, conclusão e reabertura de tarefa e ocorrência, atividades simultâneas, grupos sem horário e sem data, navegação e logout. Sintaxe validada com node --check.
- Prévia temporária em http://localhost:18132/ com H2 em memória e cookie exclusivo. Capturas de agenda e modal em target/agenda, fora do Git. Sem alteração na base pessoal. Dispositivos físicos, leitores de tela e fusos alternativos não validados.

## KR-013 — Aceitação e atualização local em 21/12/2026

Gustavo aprovou a identidade visual e a agenda diária para o MVP. Refinamentos adicionais de UX ficam no backlog. Próxima etapa planejada — KR-014.

- Exclusividade confirmada. Git íntegro e árvore limpa na revisão ae9e8e8. Reutilizadas as evidências da KR-013.2 sem repetir a suíte.
- Maven offline com POM original em diretório isolado. O repackage do Spring Boot gerou JAR com JarLauncher, KairosApplication e 79 bibliotecas. V5 e recursos estáticos conferidos contra a fonte. SHA-256 do artefato instalado em 21/12/2026 — 80A92A9483800940FFE30DF7ACC3C2DE3896980FD86C3A78331218CD50C9ACB3.
- JAR anterior preservado. A primeira verificação de parada ainda listou o PID do Java. Operação interrompida e retomada com autorização após confirmação de saída e porta livre.
- PostgreSQL encerrado pelo pg_ctl. Backup frio privado com SHA-256, restauração de 1.340 arquivos idênticos por hash e inicialização da cópia em loopback separado. Cópia encerrada e hash do ZIP reconferido antes da troca.
- Flyway validou cinco migrações e aplicou somente V5 à base V4. A alteração adiciona uma coluna anulável sem preenchimento. A aplicação iniciou em localhost:8080. HTML, CSS e JavaScript idênticos às fontes e HTTP 200, assim como o endpoint CSRF. Sessão, tarefas e rotina retornaram 401 sem autenticação. Sem consulta aos registros pessoais.

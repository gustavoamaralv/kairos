# Arquitetura do KAIROS

O MVP é um monólito modular em Java 21. Um processo Spring Boot serve a API e a interface na mesma origem e persiste dados em um PostgreSQL dedicado.

| Pacote ou diretório | Responsabilidade |
|---|---|
| `br.com.kairos.account` | Conta persistente, provisionamento local e identidade para o Spring Security |
| `br.com.kairos.security` | Autenticação, sessão, CSRF, cabeçalhos e limitação de login |
| `br.com.kairos.activity` | Estados explícitos (`PENDING`, `DONE`, `MISSED`, `CANCELLED`), motivos estruturados, validação de transição e histórico auditável de alterações |
| `br.com.kairos.task` | Validação, transações, autorização por titular, estados, histórico e CRUD de tarefas |
| `br.com.kairos.habit` | Hábitos recorrentes, linha do tempo de recorrência, rotina diária, ocorrências e histórico |
| `br.com.kairos.goal` | Metas quantitativas, histórico de alvos e registros de progresso |
| `br.com.kairos.hydration` | Metas diárias de hidratação e registros de consumo por data |
| `br.com.kairos.exercise` | Exercícios físicos, treinos programados integrados à Minha Rotina (`V14` `workout_plan`) e sincronização do progresso de metas vinculadas |
| `br.com.kairos.journal` | Diário rápido (check-in de humor/energia 1–5, notas, destaques e ajustes) e revisão semanal (`V13` `daily_checkin` e `weekly_review`) |
| `br.com.kairos.reminder` | Lembretes configuráveis (`5`, `10` ou `60` min antes) para tarefas e hábitos, preferências de notificação e detecção de disparos pendentes (`V15`) |
| `br.com.kairos.progress` | Indicadores de Progresso, Insights (categorias, recordes, motivos, dificuldades, dias da semana, sugestões locais, correlações com humor/energia) e Heatmap mensal/anual |
| `br.com.kairos.web` | Respostas de erro comuns à API e relógio da aplicação (`America/Sao_Paulo`) |
| `src/main/resources/static` | Interface em HTML, CSS e JavaScript |
| `src/main/resources/db/migration` | Evolução versionada do esquema via Flyway |
| `src/br` | Protótipo de console preservado fora do build Maven |

## Identidade e persistência

O perfil `provision` abre o banco e recebe credenciais pelo terminal interativo antes de encerrar. A aplicação web usa o identificador da conta autenticada para consultar tarefas, hábitos e rotina. As chaves estrangeiras `task.owner_id` e `habit.owner_id` vinculam cada registro à conta, e índices por conta e ID atendem às listagens. Alterações são transacionais. A versão gerenciada pelo JPA detecta atualizações concorrentes no banco e permite devolver HTTP 409, assim como conflitos de integridade única.

Para hábitos recorrentes (migração `V2`), `habit_schedule` registra a linha do tempo de recorrência (`effective_from`, máscara de dias da semana `weekdays_mask` e estado `active`), permitindo alterar a recorrência futura, pausar ou arquivar a partir do dia seguinte (preservando as ocorrências programadas ou registradas até o dia atual) e retomar sem reescrever o passado. Somente ocorrências realizadas são gravadas em `habit_occurrence`, com restrição única em `(habit_id, occurrence_date)`; estados pendente e não realizado são derivados da data atual no fuso `America/Sao_Paulo` (configurável por `kairos.timezone`).

A migração aditiva `V3` cria `goal`, `goal_target`, `goal_entry`, `hydration_goal`, `hydration_entry` e `exercise_entry`. Alterações do alvo de metas entram em vigor no período seguinte. Após a primeira configuração da meta de hidratação, alterações entram em vigor no dia seguinte. O registro de exercício e o progresso vinculado são sincronizados na mesma transação, com unicidade por meta e exercício.

O Flyway controla o histórico do esquema (`V1` a `V16`) e o Hibernate valida os mapeamentos (`ddl-auto=validate`). O navegador solicita um token CSRF antes da primeira escrita e o renova após mudanças de autenticação. Os valores retornados da API entram no DOM como texto.

## API

| Método e rota | Resultado |
|---|---|
| `GET /api/auth/csrf` | Nome do cabeçalho e token CSRF |
| `POST /api/auth/register` | Cadastro pendente por e-mail único e senha, com envio de código de 6 dígitos, HTTP 201 |
| `POST /api/auth/verify-email` | Confirmação de propriedade do e-mail por código válido e de uso único, HTTP 204 |
| `POST /api/auth/resend-verification` | Reenvio de código de confirmação respeitando cooldown de 60s, HTTP 202 |
| `POST /api/auth/forgot-password` | Solicita envio de código de 6 dígitos para redefinição de senha no e-mail verificado, HTTP 202 |
| `POST /api/auth/reset-password` | Valida código de uso único (10 min, até 5 tentativas) e redefine a senha (BCrypt), HTTP 204 |
| `POST /api/auth/login` | Login por formulário codificado (e-mail verificado ou usuário legado), HTTP 204 |
| `GET /api/auth/session` | Usuário autenticado |
| `POST /api/auth/logout` | Encerramento da sessão, HTTP 204 |
| `GET /api/tasks` | Tarefas da conta, das mais novas para as mais antigas |
| `POST /api/tasks` | Cria tarefa pendente, HTTP 201 |
| `GET /api/tasks/{id}` | Consulta tarefa da conta |
| `PUT /api/tasks/{id}` | Atualiza nome, categoria, anotações, data programada, horário e duração |
| `PATCH /api/tasks/{id}/completion` | Define `completed` como `true` ou `false` (`DONE` ou `PENDING`) |
| `PATCH /api/tasks/{id}/state` | Altera o estado da tarefa (`PENDING`, `DONE`, `MISSED`, `CANCELLED`), com `expectedState`, `reason` e `details` opcionais |
| `PATCH /api/tasks/{id}/observation` | Adiciona, atualiza ou limpa a observação da tarefa (até 500 caracteres) |
| `GET /api/tasks/{id}/history` | Lista o histórico de alterações de estado da tarefa |
| `DELETE /api/tasks/{id}` | Exclui a tarefa, HTTP 204 |
| `GET /api/habits` | Hábitos da conta (ativos, pausados e arquivados) |
| `POST /api/habits` | Cria hábito recorrente ativo, HTTP 201 |
| `GET /api/habits/{id}` | Consulta hábito da conta |
| `PUT /api/habits/{id}` | Atualiza dados e recorrência futura de hábito não arquivado |
| `POST /api/habits/{id}/pause` | Pausa hábito ativo a partir da data efetiva |
| `POST /api/habits/{id}/resume` | Retoma hábito pausado |
| `POST /api/habits/{id}/archive` | Arquiva hábito preservando histórico |
| `GET /api/habits/{id}/history` | Histórico individual por período (`from` e `to`, padrão 30 dias até hoje) |
| `PATCH /api/habits/{id}/occurrences/{date}` | Marca como realizado ou reabre ocorrência válida até hoje |
| `PATCH /api/habits/{id}/occurrences/{date}/state` | Altera o estado da ocorrência na data (`PENDING`, `DONE`, `MISSED`, `CANCELLED`), sem alterar a recorrência |
| `PATCH /api/habits/{id}/occurrences/{date}/observation` | Adiciona, atualiza ou limpa a observação individual da ocorrência na data |
| `DELETE /api/habits/{id}/occurrences/{origin}` | Exclui somente a ocorrência selecionada (`scope=ONLY_THIS`) ou encerra a recorrência desta data em diante (`scope=THIS_AND_FOLLOWING`), preservando registros históricos |
| `GET /api/habits/{id}/occurrences/{date}/history` | Lista o histórico de alterações de estado da ocorrência na data |
| `GET /api/routine` | Rotina do dia (`date` opcional, padrão hoje em `America/Sao_Paulo`) |
| `GET /api/routine/upcoming` | Hábitos programados nos sete dias seguintes, usando a linha do tempo das recorrências |
| `GET /api/progress` | Indicadores por dia e por período de meta. Aceita `days=7`, `days=30` ou o par `from` e `to` no formato ISO |
| `/api/goals` | Cadastro, edição, arquivamento, histórico e registros manuais de metas |
| `/api/hydration` | Consulta diária, atualização de meta, registros de consumo e histórico |
| `/api/exercises` | Cadastro, consulta, edição e exclusão de exercícios e seus vínculos com metas |
| `/api/workouts` | Dashboard semanal e CRUD de treinos programados (`POST /{id}/complete` registra exercício, atualiza metas e conclui na rotina) |
| `/api/journal/checkins` | Check-in diário de humor (1–5), energia (1–5), nota, destaques e ajustes (`GET`/`PUT`/`DELETE`) |
| `/api/journal/reviews` | Revisão semanal de vitórias, obstáculos e ajustes de metas (`GET`/`PUT`) |
| `GET /api/insights/heatmap` | Heatmap de consistência mensal ou anual (`mode=month|year`, `year`, `month`) com dias ativos, perfeitos, maior sequência e check-ins |
| `/api/reminders` | Dashboard, cadastro/edição (`5`/`10`/`60` min), remoção, preferências e `/api/reminders/due` para disparo em tempo real |

Registros inexistentes ou de outra conta retornam 404. Autenticação ausente retorna 401 na consulta protegida. Uma escrita com token CSRF ausente ou inválido retorna 403. O limite de login retorna 429 e `Retry-After`. Na frequência `DAILY`, a API padroniza `weekdays` como lista vazia (`[]`) na saída e aceita lista vazia ou nula na entrada.

O Progresso carrega ocorrências, registros e metas em lotes limitados por intervalo e pela conta da sessão. Os períodos de meta acumulam desde o início do período até a data final solicitada. Desde a `V11`, tarefas também persistem `completed_at` em UTC para derivar pontualidade (`EARLY`, `ON_TIME`, `LATE`) e histórico de conclusão.

### Insights

`GET /api/insights?days=7|30|90` usa a conta autenticada e o fuso da aplicação. Os recortes terminam hoje e incluem 7, 30 ou 90 dias corridos. A consulta reaproveita a recorrência usada pelo Progresso e a classificação de pontualidade da V11. A KR-017.1 usa o esquema existente.

A KR-017.2 acrescenta à mesma resposta `reasons`, `withoutReason`, `difficulties` e `weekdays`. O motivo de cada atividade não realizada é o do registro mais recente de `activity_state_change` com novo estado `MISSED`. A leitura usa os identificadores da própria conta, obtidos da recorrência e das tarefas dela. O ranking agrupa por tarefa ou hábito, ordena por quantidade e percentual de não realização e mostra até 10 itens. Considera-se amostra pequena abaixo de 3 avaliações por item e de 5 por dia da semana. O dia da semana segue a data programada. Sem avaliações, o percentual fica indisponível (`null`). As observações livres dos usuários não são expostas. Nenhuma migração foi criada.

A KR-017.3 inclui em `GET /api/insights` os campos `suggestions` e `enoughDataForSuggestions`. `InsightSuggestions` aplica regras locais e determinísticas sobre os indicadores já calculados, na ordem motivo recorrente, atividade com mais dificuldade, tarefas concluídas após o horário e dia da semana com menor conclusão, e devolve no máximo três itens. Exige ao menos 5 resultados avaliados. Os textos são gerados em Java, sem chamadas externas, sem IA e sem alterar tarefas ou hábitos.

- Taxa de conclusão considera tarefas datadas e ocorrências de hábitos com resultado registrado no período. O denominador inclui realizações e marcações de não realização de atividades que já chegaram à data e ao horário programados. Sem resultados elegíveis, a taxa fica indisponível. Pendências e cancelamentos ficam fora.
- Tarefas antecipadas entram pela data real de conclusão e exigem pontualidade classificada como `EARLY`. Tarefas legadas sem instante de conclusão podem contribuir para a taxa pela data agendada e estado conhecido. Antecipação e sequência exigem uma data de conclusão registrada para tarefas.
- A melhor sequência conta dias consecutivos com pelo menos um hábito realizado naquela data ou uma tarefa com conclusão registrada naquele dia. Cada dia conta uma vez. Em caso de empate, prevalece a primeira sequência. As métricas refletem o estado atual dos registros, incluindo reaberturas e correções.

O histórico de metas aceita até 60 períodos por contagem ou até 366 datas inclusivas por intervalo explícito. Por intervalo, devolve os períodos de calendário que o interceptam e acumula somente os registros dentro das datas pedidas. Os limites canônicos do período preservam a referência das anotações. A conclusão usa valores exatos, com minutos inteiros nos registros de exercícios associados a metas em horas. A API arredonda os valores de exibição após determinar o atingimento.

Edição e arquivamento de metas, mudanças de progresso manual e sincronização de exercícios usam o mesmo bloqueio por meta. Vínculos múltiplos são bloqueados por ordem crescente de ID. Atualizações do mesmo exercício são serializadas por seu ID. A V6 mantém as chaves estrangeiras e a unicidade do vínculo e exige correspondência entre origem do registro e presença do exercício. A titularidade e a compatibilidade de unidade são validadas na aplicação durante a transação.

### Sequências e anotações

O endpoint autenticado `GET /api/activity-insights/{kind}/{subjectId}` retorna a sequência atual, a maior sequência e as anotações da atividade. Use `HABIT` ou `GOAL` com o identificador da atividade e `HYDRATION/0` para a hidratação da conta. `PUT` e `DELETE` em `/notes/{date}` salvam ou removem uma anotação pela data local da ocorrência ou do início do período de meta.

As sequências são calculadas dos registros e vigências existentes. Um período aberto pode somar quando atingido e só interrompe a sequência após encerrar sem realização. Dias não programados ou pausados ficam fora da sequência de hábitos. A hidratação começa na primeira vigência configurada e metas arquivadas consideram os períodos até o arquivamento.

A migração V4 cria uma anotação por conta, atividade e período. A criação exige uma ocorrência programada que deixou de ser realizada ou um período de meta encerrado abaixo do alvo. Anotações existentes permanecem disponíveis após correções retroativas. Alterações na frequência ou no início de metas preservam os períodos já anotados.

## Referência técnica

| Origem versionada no FinanceControl Web | Uso no KAIROS |
|---|---|
| [SecurityConfig.java](https://github.com/gustavoamaralv/financecontrol-web/blob/main/src/main/java/br/com/financecontrol/security/SecurityConfig.java) · blob `9121ca2` | Adaptação do fluxo de autenticação JPA, BCrypt fator 12, formulário HTTP, login e logout HTTP 204 e cabeçalhos. O KAIROS usa o repositório padrão de CSRF em sessão. |
| [AuthRateLimiter.java](https://github.com/gustavoamaralv/financecontrol-web/blob/main/src/main/java/br/com/financecontrol/security/AuthRateLimiter.java) e [AuthRateLimitFilter.java](https://github.com/gustavoamaralv/financecontrol-web/blob/main/src/main/java/br/com/financecontrol/security/AuthRateLimitFilter.java) · blobs `70c5b2f` e `141cefb` | Adaptação da janela com expiração, memória limitada e filtro antes da autenticação. Reserva atômica por endereço da conexão direta. |
| [Usuario.java](https://github.com/gustavoamaralv/financecontrol-web/blob/main/src/main/java/br/com/financecontrol/model/Usuario.java), [UsuarioRepository.java](https://github.com/gustavoamaralv/financecontrol-web/blob/main/src/main/java/br/com/financecontrol/repository/UsuarioRepository.java) e [pom.xml](https://github.com/gustavoamaralv/financecontrol-web/blob/main/pom.xml) · blobs `f175ecd`, `e085e30` e `c46238b` | Referência para conta JPA, busca por identificador e combinação PostgreSQL/Flyway. Esquema próprio do KAIROS. |
| [index.html](https://github.com/gustavoamaralv/financecontrol-web/blob/main/src/main/resources/static/index.html) e [app.js](https://github.com/gustavoamaralv/financecontrol-web/blob/main/src/main/resources/static/app.js) · blobs `babbbcd` e `8c86119` | Referência para frontend estático, formulário, cliente HTTP e renovação do CSRF. Interface KAIROS original. |
| `V4__email_verification.sql`, `Usuario.java`, `EmailVerificationService.java` e `AuthController.java` (HEAD versionado do FinanceControl Web) | Referência na `KR-018` para colunas de verificação em conta, código numérico de 6 dígitos com hash BCrypt, validade de 10 minutos, bloqueio após 5 tentativas, cooldown de 60s no reenvio e bloqueio de login enquanto `email_verified = false`. O envio SMTP do KAIROS foi implementado com sockets TLS nativos do JDK 21, sem novas dependências Maven. |

A leitura do FinanceControl foi limitada aos arquivos versionados acessíveis pelo conector GitHub. As migrações SQL, os testes de segurança e o tratador de erros da referência ficaram sem confirmação. O KAIROS implementa esses artefatos com código próprio.

O FinanceControl referencia Java 25. O KAIROS usa Spring Boot 4.2.1 com `--release 21`. Os scripts Maven Wrapper vêm da distribuição Apache 3.3.4, com Maven 3.10.3 e checksum fixado. [Requisitos do Spring Boot](https://docs.spring.io/spring-boot/system-requirements.html) · [Apache Maven Wrapper](https://maven.apache.org/tools/wrapper/)

## Agenda diária — KR-016.1

A agenda renderiza tarefas e rotina assim que as duas consultas retornam. O navegador busca hidratação da data selecionada e próximos hábitos em paralelo para o painel lateral. Metas e exercícios permanecem sob demanda. A semana de exercícios começa na segunda-feira e usa datas de calendário delimitadas pelo dia informado pelo servidor, em `America/Sao_Paulo` na configuração padrão.

A V5 adiciona task.scheduled_date como DATE opcional, sem valor padrão. O campo scheduledDate do JSON usa o formato AAAA-MM-DD. POST e PUT aceitam ausência ou null para uma tarefa sem data. PUT substitui os campos editáveis. PATCH de conclusão não altera a programação. A data de conclusão real continua indisponível.

A agenda combina as tarefas do titular com as ocorrências devolvidas por /api/routine na data selecionada. A janela existente da rotina vai de 730 dias atrás a 366 dias à frente. Tarefas fora dessa janela continuam acessíveis em Tarefas. A hora destacada usa o relógio do navegador em America/Sao_Paulo, fuso padrão do servidor. Não há conversão de horário nas datas de calendário.

O navegador posiciona os blocos por minuto e distribui intervalos sobrepostos em colunas reutilizáveis. A régua termina à meia-noite. Para eventos curtos ou sem duração, a área interativa tem pelo menos 24 px e a faixa lateral indica a duração disponível. Uma tarefa pendente passa a aparecer como atrasada após sua data ou horário programado. Os hábitos exibem o estado da ocorrência retornado pelo servidor. O painel conta as atividades concluídas da data selecionada e exibe até cinco próximas atividades com horário a partir do momento atual, incluindo os próximos sete dias.

## Calendário integrado — KR-016.2

`GET /api/routine/range?from=AAAA-MM-DD&to=AAAA-MM-DD` retorna uma lista de `RoutineView` para o titular da sessão. O intervalo é inclusivo, limitado a 42 dias e recortado pela janela de consulta da rotina diária. Cada dia dentro da janela aparece na resposta, inclusive quando a lista de ocorrências está vazia. O serviço reutiliza o carregamento em lote de hábitos, vigências e realizações.

Semana e mês combinam essas ocorrências com as tarefas já carregadas da conta. A semana usa o mesmo cálculo de posições e sobreposições da agenda diária. As datas civis são manipuladas em UTC no navegador para preservar o dia do calendário, e cada ação de hábito usa a data da ocorrência selecionada. O formulário rápido e as operações de escrita continuam nos endpoints existentes.

### Escala temporal — KR-016.2A

As grades diária e semanal usam a mesma escala de 96 px por hora e subdivisões de 15 minutos. A posição e a altura dos blocos vêm do minuto de início e da duração dentro do dia. Um bloco que termina no início do próximo libera a coluna. Atividades com horário e sem duração aparecem como marcas no instante correspondente. A seção de atividades breves oferece botões maiores para esses registros e para os blocos com menos de 24 px de altura.

## Estados, motivos e histórico — KR-016.4

A migração aditiva `V7` separa o estado atual da atividade do histórico de transições:

- `task` e `habit_occurrence` mantêm `state` (`PENDING`, `DONE`, `MISSED`, `CANCELLED`), preservando `task.completed = (state = 'DONE')` e permitindo `habit_occurrence.completed_at` nulo enquanto a ocorrência não estiver concluída. Na reabertura de ocorrência de hábito, a linha de `habit_occurrence` permanece para manter a integridade referencial do histórico.
- `activity_state_change` registra cada transição ou atualização de detalhes (`changed_at` em UTC, `previous_state`, `new_state`, `reason` opcional do enum `MissedReason` e `details` até 500 caracteres restritos a `new_state = 'MISSED'`), vinculada exclusivamente a `task_id` ou `occurrence_id` (`ON DELETE CASCADE`). Na migração `V6 -> V7`, realizações anteriores de hábitos geram evento inicial `DONE` com `completed_at`; tarefas anteriores preservam o estado atual sem timestamp histórico inventado.
- Transições diretas entre estados finais exigem reabertura prévia para `PENDING` (`409 Conflict`). As escritas bloqueiam o titular (`PESSIMISTIC_WRITE` em `Task` ou `Habit`) e validam `expectedState` opcional (`409 Conflict` em corrida concorrente). Datas futuras de hábitos aceitam `CANCELLED` e reabertura para `PENDING`, mantendo bloqueados `DONE` e `MISSED` (`400 Bad Request`).
- Atividades `CANCELLED` saem dos denominadores de progresso diário, resumo da rotina, `/api/progress` e `streaks`. No dia atual de `/api/progress`, apenas ocorrências com horário futuro ainda em `PENDING` aguardam o horário programado para entrar no denominador `scheduled`; ocorrências marcadas como `DONE` ou `MISSED` são contabilizadas imediatamente.

## Conclusão e pontualidade de tarefas — KR-016.6

A V11 adiciona `task.completed_at` anulável em UTC. A conclusão grava o mesmo instante no estado atual e no histórico, sob o bloqueio da tarefa. Repetir `DONE` preserva o instante. Reabrir limpa o instante atual e conserva o histórico. Tarefas já concluídas na V10 mantêm seu estado com instante desconhecido.

`PATCH /api/tasks/{id}/state` e `PATCH /api/tasks/{id}/completion` exigem `confirmedScheduledDate=AAAA-MM-DD` na query para concluir uma tarefa programada para uma data futura. A data informada deve coincidir com a programação sob bloqueio. Concluir preserva a programação.

A API deriva `punctuality` no fuso configurado por `kairos.timezone`. Antes do início é `EARLY`, do início ao fim inclusive é `ON_TIME` e após o fim é `LATE`. O cálculo usa a data, o horário e a duração da programação vigente e o instante real da conclusão. Sem qualquer um desses dados, a pontualidade fica indisponível.

## Escopos da programação de hábitos — KR-016.5A

A V8 preenche horário e duração nas vigências de `habit_schedule` com os valores disponíveis na V7. Cada combinação de frequência, dias, horário e duração vale a partir de `effective_from`. As alterações da série preservam as vigências anteriores e os limites de pausa, retomada e arquivamento. No cadastro, o fluxo existente aplica mudanças de programação a partir do dia seguinte para hábitos já iniciados.

A chave `(habit_id, occurrence_date)` identifica a ocorrência original, inclusive antes de materializar seu estado. O calendário e o histórico por intervalo exibem `effective_date`. A exceção pode mover a data e substituir ou limpar horário e duração. O ID persistido, o timestamp de conclusão, as transições e a data de referência das anotações são preservados. A rotina suprime a posição original quando há um deslocamento e usa a data efetiva também em progresso e sequências.

`PATCH /api/habits/{id}/occurrences/{origin}/scheduling` exige a data que o usuário tinha selecionado. `ONLY_THIS` recebe a data de destino, horário e duração. `THIS_AND_FOLLOWING` aplica a nova configuração a partir da data selecionada ou hoje, o que vier depois. `ALL` exige `confirmed: true` e aplica a partir de hoje. A data de início do hábito limita a vigência das alterações de série. `GET /api/habits/{id}/scheduling?date=AAAA-MM-DD` retorna a configuração da série na data solicitada.

O bloqueio pessimista do hábito é compartilhado com os demais comandos de escrita da conta. A restrição única em `(habit_id, effective_date)` protege as linhas persistidas. O serviço rejeita com 409 datas ocupadas por outra ocorrência efetiva, datas originais já vinculadas a outro registro e colisões entre o destino de uma exceção e a recorrência. Operações sobre hábitos de outra conta retornam 404.

## Histórico de programação — KR-016.5C

A V9 adiciona `activity_schedule_change` com um vínculo exclusivo por registro a tarefa, ocorrência ou série de hábito. Cada evento guarda timestamp UTC, datas, horários, durações e máscaras semanais aplicáveis antes e depois, além da observação opcional de até 500 caracteres. Edições de série geram um único evento quando alteram a configuração. As ocorrências existentes e futuras mantêm seus vínculos e a contagem de reagendamentos individuais pode usar o escopo `INDIVIDUAL`.

Os serviços verificam o titular e bloqueiam a tarefa ou hábito antes de comparar a programação e persistir o evento na transação da mudança. Os formulários enviam a programação exibida para detectar alterações concorrentes. Os endpoints `/scheduling/history` da tarefa, da ocorrência e do hábito entregam o histórico de programação. A interface intercala os eventos individuais com o histórico de estados, mantendo uma consulta própria para a recorrência.

## Cadastro por e-mail, verificação e acesso local — KR-018

A migração aditiva `V10__email_registration_and_verification.sql` amplia `kairos_user.username` para `VARCHAR(254)` e adiciona `email` (`UNIQUE`, anulável para contas legadas), `email_verified` (`DEFAULT TRUE`, mantendo contas anteriores ativas), `verification_code_hash`, `verification_expires_at`, `verification_attempts` e `verification_last_sent_at`.

Novas contas cadastradas em `POST /api/auth/register` normalizam o e-mail em minúsculas, exigem senha entre 8 caracteres e 72 bytes UTF-8 com letra maiúscula e símbolo (hash BCrypt custo 12), permanecem com `email_verified = false` (`AccountPrincipal.isEnabled() == false`) até a confirmação em `POST /api/auth/verify-email` e recebem um código numérico de 6 dígitos gerado com `SecureRandom` e persistido exclusivamente como hash BCrypt. O código expira em 10 minutos, é invalidado após uso único ou após 5 tentativas incorretas (sob bloqueio `PESSIMISTIC_WRITE`) e respeita intervalo mínimo de 60 segundos para reenvio em `POST /api/auth/resend-verification`, além de CSRF e cotas por origem em `LoginRateLimitFilter`. Contas legadas sem `@` continuam autenticando por nome de usuário e preservam integralmente seus registros.

A configuração SMTP fica fora do Git via `spring.config.import=optional:file:${KAIROS_MAIL_CONFIG:./private/mail.properties}` ou variáveis `KAIROS_MAIL_*` / `MAIL_*`, com suporte opcional a segredo cifrado por DPAPI em `private/mail-password.dpapi` através do wrapper `kairos.cmd` (que delega ao inicializador existente `data\kairos-local\kairos.cmd`). Conexões SMTP para hosts externos exigem TLS 1.2/1.3 com verificação de identidade do servidor (`SSLParameters` `HTTPS`).

## Minha Rotina, categorias de tarefas e exclusão de ocorrências — KR-019.1

A migração aditiva `V12__routine_categories_observations_and_exclusions.sql` acrescenta `category` (`VARCHAR(40)`) e `observation` (`VARCHAR(500)`) em `task`, além de `observation` (`VARCHAR(500)`) e `deleted` (`BOOLEAN NOT NULL DEFAULT FALSE`) em `habit_occurrence`, preservando `V1`–`V11`.

- **Cadastro unificado:** atividades únicas reutilizam `task` e atividades recorrentes reutilizam `habit` / `habit_schedule`, sem modelos paralelos nem duplicação de registros. Intervalos de início e fim são convertidos em `scheduledTime` e `durationMinutes`.
- **Exclusão de ocorrências recorrentes:** em `ONLY_THIS`, a linha de `habit_occurrence` permanece persistida com `deleted = true`, impedindo o reaparecimento da ocorrência após recarregar ou reiniciar e preservando as chaves estrangeiras de `activity_state_change` e `activity_schedule_change`. Em `THIS_AND_FOLLOWING`, `habit_schedule` recebe fronteira inativa a partir da data selecionada e ocorrências materializadas daquela data em diante são marcadas com `deleted = true`, preservando integralmente os registros históricos das datas anteriores.
- **Progresso por categoria:** `GET /api/progress` retorna `categories`, agrupando de forma case-insensitive as tarefas e ocorrências de hábitos categorizadas do período, sem duplicar após reaberturas e ignorando itens `CANCELLED` ou ocorrências excluídas. Atividades sem categoria permanecem contabilizadas normalmente no progresso diário.

## Diário, Heatmaps, Categorias, Recordes e Correlações — KR-020 (`V13`)

A migração aditiva `V13__daily_journal_and_reviews.sql` cria as tabelas `daily_checkin` (única por `(owner_id, entry_date)`) e `weekly_review` (única por `(owner_id, week_start)`), expostas pelo pacote `br.com.kairos.journal` (`GET`/`PUT`/`DELETE /api/journal/checkins` e `GET`/`PUT /api/journal/reviews`).

No pacote `br.com.kairos.progress`:
- `InsightsService` contabiliza imediatamente atividades de hoje marcadas como `MISSED` (independentemente do horário programado) e inclui tarefas sem `scheduledDate` (`DONE`/`MISSED`) usando a data real de conclusão ou de marcação `MISSED`.
- `GET /api/insights?days=7|30|90` também retorna `categories`, `records` e `correlations` (comparativo de taxa de conclusão em dias de humor/energia altos 4–5 vs. baixos 1–2 a partir dos check-ins do Diário).
- `GET /api/insights/heatmap?mode=month|year&year=AAAA&month=MM` calcula a grade diária de intensidade (níveis 0–4), dias ativos, dias 100%, maior sequência e vínculo opcional com humor/energia do dia.

## Recuperação de senha, Treinos programados e Antecipação de hábitos — KR-020 (`V14`)

A migração aditiva `V14__password_reset_and_workout_plans.sql`:
- Adiciona em `kairos_user` as colunas `reset_code_hash`, `reset_expires_at`, `reset_attempts` e `reset_last_sent_at`. `POST /api/auth/forgot-password` e `POST /api/auth/reset-password` seguem as mesmas proteções da confirmação de cadastro (BCrypt, código de 6 dígitos, validade de 10 min, até 5 tentativas, cooldown de 60s e `LoginRateLimitFilter`).
- Cria a tabela `workout_plan` (pacote `br.com.kairos.exercise`, `/api/workouts`). Quando `showInRoutine = true`, o serviço cria e vincula automaticamente um `task` (recorrência `ONCE`) ou `habit` (`DAILY`/`WEEKLY`) correspondente. `POST /api/workouts/{id}/complete` registra o exercício no histórico, sincroniza as metas vinculadas e conclui a ocorrência na rotina na mesma transação.

Em `br.com.kairos.habit`, `PATCH /api/habits/{id}/occurrences/{date}` e `/state` passam a aceitar `confirmedScheduledDate` para conclusão antecipada de ocorrências futuras, expondo `completedAt` e `completedEarly` em `RoutineItem`. A ocorrência permanece visível na data programada com selo **`Concluída antecipadamente`** e contabilizada em **Insights -> Antecipadas**.

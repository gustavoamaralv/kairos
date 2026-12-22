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
| `br.com.kairos.exercise` | Exercícios físicos e sincronização do progresso de metas vinculadas |
| `br.com.kairos.web` | Respostas de erro comuns à API e relógio da aplicação (`America/Sao_Paulo`) |
| `src/main/resources/static` | Interface em HTML, CSS e JavaScript |
| `src/main/resources/db/migration` | Evolução versionada do esquema via Flyway |
| `src/br` | Protótipo de console preservado fora do build Maven |

## Identidade e persistência

O perfil `provision` abre o banco e recebe credenciais pelo terminal interativo antes de encerrar. A aplicação web usa o identificador da conta autenticada para consultar tarefas, hábitos e rotina. As chaves estrangeiras `task.owner_id` e `habit.owner_id` vinculam cada registro à conta, e índices por conta e ID atendem às listagens. Alterações são transacionais. A versão gerenciada pelo JPA detecta atualizações concorrentes no banco e permite devolver HTTP 409, assim como conflitos de integridade única.

Para hábitos recorrentes (migração `V2`), `habit_schedule` registra a linha do tempo de recorrência (`effective_from`, máscara de dias da semana `weekdays_mask` e estado `active`), permitindo alterar a recorrência futura, pausar ou arquivar a partir do dia seguinte (preservando as ocorrências programadas ou registradas até o dia atual) e retomar sem reescrever o passado. Somente ocorrências realizadas são gravadas em `habit_occurrence`, com restrição única em `(habit_id, occurrence_date)`; estados pendente e não realizado são derivados da data atual no fuso `America/Sao_Paulo` (configurável por `kairos.timezone`).

A migração aditiva `V3` cria `goal`, `goal_target`, `goal_entry`, `hydration_goal`, `hydration_entry` e `exercise_entry`. Alterações do alvo de metas entram em vigor no período seguinte. Após a primeira configuração da meta de hidratação, alterações entram em vigor no dia seguinte. O registro de exercício e o progresso vinculado são sincronizados na mesma transação, com unicidade por meta e exercício.

O Flyway controla o histórico do esquema (`V1` a `V3`) e o Hibernate valida os mapeamentos. O navegador solicita um token CSRF antes da primeira escrita e o renova após mudanças de autenticação. Os valores retornados da API entram no DOM como texto.

## API

| Método e rota | Resultado |
|---|---|
| `GET /api/auth/csrf` | Nome do cabeçalho e token CSRF |
| `POST /api/auth/login` | Login por formulário codificado, HTTP 204 |
| `GET /api/auth/session` | Usuário autenticado |
| `POST /api/auth/logout` | Encerramento da sessão, HTTP 204 |
| `GET /api/tasks` | Tarefas da conta, das mais novas para as mais antigas |
| `POST /api/tasks` | Cria tarefa pendente, HTTP 201 |
| `GET /api/tasks/{id}` | Consulta tarefa da conta |
| `PUT /api/tasks/{id}` | Atualiza nome, anotações, data programada, horário e duração |
| `PATCH /api/tasks/{id}/completion` | Define `completed` como `true` ou `false` (`DONE` ou `PENDING`) |
| `PATCH /api/tasks/{id}/state` | Altera o estado da tarefa (`PENDING`, `DONE`, `MISSED`, `CANCELLED`), com `expectedState`, `reason` e `details` opcionais |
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
| `GET /api/habits/{id}/occurrences/{date}/history` | Lista o histórico de alterações de estado da ocorrência na data |
| `GET /api/routine` | Rotina do dia (`date` opcional, padrão hoje em `America/Sao_Paulo`) |
| `GET /api/routine/upcoming` | Hábitos programados nos sete dias seguintes, usando a linha do tempo das recorrências |
| `GET /api/progress` | Indicadores por dia e por período de meta. Aceita `days=7`, `days=30` ou o par `from` e `to` no formato ISO |
| `/api/goals` | Cadastro, edição, arquivamento, histórico e registros manuais de metas |
| `/api/hydration` | Consulta diária, atualização de meta, registros de consumo e histórico |
| `/api/exercises` | Cadastro, consulta, edição e exclusão de exercícios e seus vínculos com metas |

Registros inexistentes ou de outra conta retornam 404. Autenticação ausente retorna 401 na consulta protegida. Uma escrita com token CSRF ausente ou inválido retorna 403. O limite de login retorna 429 e `Retry-After`. Na frequência `DAILY`, a API padroniza `weekdays` como lista vazia (`[]`) na saída e aceita lista vazia ou nula na entrada.

O Progresso carrega ocorrências, registros e metas em lotes limitados por intervalo e pela conta da sessão. Os períodos de meta acumulam desde o início do período até a data final solicitada. O histórico por data de conclusão das tarefas permanece indisponível, pois o modelo de tarefas registra apenas o estado atual.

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

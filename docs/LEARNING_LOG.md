# KAIROS — Registro de Aprendizado

## 1. Objetivo

Documentar a evolução técnica do desenvolvedor durante a construção do KAIROS (anteriormente denominado TIKADO), registrando conceitos estudados, atividades práticas e conhecimentos demonstrados.

O aprendizado será progressivo, acompanhando as fases do roadmap.

## 2. Fase 01 — Fundamentos de Java

Status: Em andamento.

### TK-000 — Planejamento do projeto

Conceitos apresentados:

- Visão do produto.
- Roadmap de desenvolvimento.
- Documentação viva.
- Definition of Done.
- Desenvolvimento incremental.
- Produto mínimo viável (MVP).

Atividades realizadas:

- Definição dos objetivos do projeto.
- Planejamento das funcionalidades.
- Organização das fases de desenvolvimento.
- Definição da metodologia de aprendizado.

### TK-001 — Criação do projeto Java

Conceitos apresentados:

- Código-fonte.
- Estrutura inicial de um projeto Java.
- Ambiente de desenvolvimento.
- JDK.
- Build system.

Atividades realizadas:

- Criação de um projeto Java no IntelliJ IDEA.
- Configuração do Java 21 LTS.
- Identificação dos arquivos e diretórios iniciais.

### TK-002 — Git, GitHub e documentação

Status: Concluída (`7703685` publicado em `origin/main`).

Conceitos apresentados:

- Git e GitHub.
- Repositório local.
- Branch.
- Arquivos não rastreados.
- Arquivo .gitignore.
- Wildcards e regras de exclusão.
- Markdown.
- README.
- Code review.
- Testes de regressão.
- Escopo de atuação.
- Princípio do menor privilégio.
- Segurança desde o início.
- Proteção de dados sensíveis.
- Changelog.
- Unreleased e release.
- Working Directory (área de trabalho).
- Staging Area (área de preparação do commit).
- Commit (registro de alterações no histórico) e mensagens padronizadas.
- Encoding (codificação de caracteres).
- UTF-8.
- Patch e aplicação controlada de correções.
- Direitos autorais reservados e licenciamento de software (visibilidade pública vs. licença de código aberto).
- Repositório remoto (origin).
- Publicação de commits (push) e vinculação de branch remota (upstream).

Comandos utilizados:

| Comando | Finalidade |
|---|---|
| git --version | Verificar a versão instalada do Git. |
| git init | Inicializar um repositório local. |
| git status | Consultar a situação do repositório. |
| git branch -M main | Renomear a branch principal para main. |
| Get-Content .gitignore | Consultar o conteúdo do arquivo no PowerShell. |
| mkdir docs | Criar o diretório de documentação. |
| git diff --cached --stat | Resumir as alterações preparadas para o commit. |
| git diff --stat | Resumir as alterações ainda não preparadas dos arquivos rastreados. |
| Get-Content docs/PROJECT_STATUS.md -Encoding UTF8 | Ler o documento explicitamente em UTF-8. |
| Get-Content .gitignore -Encoding UTF8 | Ler as regras de exclusão explicitamente em UTF-8. |
| git apply | Aplicar um arquivo de patch com alterações no repositório local. |
| git add | Adicionar novos arquivos ou atualizar modificações na Staging Area. |
| git commit -m | Registrar alterações preparadas no histórico local com mensagem descritiva. |
| git remote add origin | Configurar o endereço do repositório remoto principal no GitHub. |
| git remote -v | Verificar os endereços remotos configurados para leitura e envio. |
| git push -u origin main | Publicar os commits locais no GitHub e vincular main ao upstream origin/main. |

Atividades realizadas:

- Inicialização do controle de versões.
- Padronização da branch principal.
- Configuração do .gitignore.
- Organização da documentação inicial.
- Aplicação de diretrizes preventivas de segurança.
- Identificação de documentos vazios na área de preparação e confirmação do conteúdo na área de trabalho.
- Verificação da leitura de caracteres acentuados em UTF-8.
- Aplicação de patch de revisão documental no repositório local.
- Definição da estratégia inicial de licenciamento (repositório público com direitos autorais reservados, sem licença aberta).
- Atualização da Staging Area e realização do primeiro commit (`99fee7a`).
- Criação do repositório público no GitHub, vinculação do remoto `origin` e realização do primeiro `push` com definição de upstream (`origin/main`).
- Conclusão e aprovação na avaliação conceitual de aprendizado da atividade.
- Publicação da consolidação documental final (`7703685`) em `origin/main` e sincronização das fontes do projeto ChatGPT.

Conhecimentos demonstrados (em avaliação acompanhada, sem presunção de autonomia plena):

- Compreensão do papel distinto entre Working Directory, Staging Area, histórico local (commit) e repositório remoto (origin e upstream).
- Compreensão da função preventiva do .gitignore e da necessidade de manter credenciais e dados pessoais fora do controle de versões público.
- Compreensão da importância da codificação UTF-8 para preservação e exibição correta de caracteres acentuados.
- Compreensão da diferença entre tornar um repositório público para portfólio e conceder licença de código aberto (reserva de direitos autorais).
- Compreensão da finalidade da documentação viva e da rastreabilidade de decisões técnicas no projeto.

Conhecimentos em consolidação ou ainda não avaliados:

- Autonomia prática na execução independente dos comandos Git e diagnóstico de estados do repositório sem orientação.
- Aplicação autônoma da verificação de codificação UTF-8 em diferentes ambientes e terminais.

### TK-003 — Primeiro programa Java

Status: Concluída (`d83de75` publicado em `origin/main`; pacote original `br.com.tikado` posteriormente migrado para `br.com.kairos` na `TK-008`).

Conceitos apresentados:

- Pacotes Java (`package` e convenção de domínio reverso `br.com.tikado`) e correspondência com a estrutura de diretórios.
- Classes Java (`class`) e relação entre o nome da classe pública e o arquivo `.java`.
- Métodos como blocos de instruções associados a uma classe e ponto de entrada da aplicação (`main`).
- Modificadores e assinatura do método principal: `public` (visibilidade pública para chamada pela JVM), `static` (execução associada à classe, sem criação prévia de objeto), `void` (ausência de valor de retorno) e argumentos `String[] args` (parâmetros de linha de comando).
- Saída padrão no console com `System.out.print` (sem quebra de linha final) e `System.out.println` (com quebra de linha ao final).
- Delimitação de blocos com chaves, encerramento de instruções com ponto e vírgula (`;`) e indentação para legibilidade e organização visual do código.
- Processo de compilação (código-fonte `.java` convertido em bytecode `.class` pelo compilador `javac`) e execução pela JVM (Java Virtual Machine).
- Diferenciação inicial entre tipos de erros (erros de sintaxe/compilação detectados antes da execução, erros em tempo de execução e erros lógicos).
- Mecanismo de bloqueio do Git (`.git/index.lock`), prevenção de operações concorrentes e verificação de processos ativos antes da remoção segura de bloqueio residual.

Atividades realizadas:

- Investigação de processos Git ativos e remoção controlada de arquivo residual `.git/index.lock`, confirmando a integridade do repositório.
- Criação do pacote `br.com.tikado` e implementação autoral da classe `Main.java` com exibição de duas mensagens de boas-vindas.
- Compilação e execução do programa Java.
- Teste intencional de erro de sintaxe pela remoção de pontos e vírgulas (`;`), leitura e diagnóstico do erro de compilação, correção do código-fonte e reteste bem-sucedido.
- Preparação de `src/br/com/tikado/Main.java` na Staging Area.
- Conclusão e aprovação na avaliação conceitual e prática da atividade.

Conhecimentos demonstrados (em avaliação acompanhada, sem presunção de domínio definitivo):

- Compreensão inicial da estrutura básica de um arquivo Java (pacote, classe pública e método `main`) e do papel de cada elemento de `public static void main(String[] args)`.
- Compreensão da diferença prática entre `print` e `println` e da função da indentação para leitura do código, distinta das regras sintáticas obrigatórias como `;` e `{}`.
- Compreensão do fluxo entre código-fonte (`.java`), compilação para bytecode (`.class`) e execução pela JVM, bem como identificação e correção de erro de sintaxe apontado pelo compilador.
- Compreensão da finalidade protetiva do `index.lock` no Git e do cuidado de verificar processos em execução antes de remover um bloqueio órfão.

Conhecimentos em consolidação ou ainda não avaliados:

- Consolidação prática e escrita autônoma recorrente da estrutura de pacotes, classes, métodos e modificadores (`public`, `static`, `void`), cuja compreensão plena evoluirá nas fases seguintes (especialmente Métodos e Programação Orientada a Objetos).
- Diagnóstico autônomo de erros em tempo de execução e erros lógicos em programas maiores.
- Autonomia contínua no fluxo completo do Git (Staging Area, commits e resolução de incidentes locais).
- Variáveis, tipos de dados, operadores, entrada de dados e estruturas de controle em Java.
- Raciocínio lógico aplicado às regras de negócio do sistema, implementação de funcionalidades e testes automatizados.

### TK-008 — Renomeação integral do projeto para KAIROS

Status: Em consolidação final (pendentes revisão final, sincronização das fontes do ChatGPT, commit e push; `TK-007` preservada como atividade a ser retomada).

Conceitos e práticas envolvidos:

- Refatoração estrutural de pacotes Java (`br.com.tikado` para `br.com.kairos`) mantendo correspondência estrita entre declarações `package`, `import` e árvore de diretórios em `src/`.
- Preservação de alterações locais não commitadas (`TK-007`) durante migração de identidade.
- Governança documental e rastreabilidade: preservação de identificadores históricos (`TK-000` a `TK-008`) e hashes de commits anteriores, adotando novo prefixo (`KR`) apenas para atividades futuras.
- Alinhamento entre repositório remoto no GitHub (`gustavoamaralv/kairos`), URL do remoto `origin` (`git remote set-url`), diretório local do projeto e estrutura reconhecida na IDE.

## 2.1. Evolução do MVP Web (KR-009 a KR-020)

A partir da `KR-009.1`, Gustavo Amaral passou a conduzir visão do produto, requisitos, regras de negócio, aprovações visuais e decisões arquiteturais com apoio de agentes de IA para implementação e testes. Os registros abaixo resumem os conceitos e práticas aplicados no código (sem presumir domínio individual sem avaliação formal).

### Principais marcos aplicados (`V1` a `V14`)

- **KR-009 / KR-010 (`V1`–`V2`):** API REST em Spring Boot 4.2.1 + Java 21, persistência PostgreSQL com Flyway, autenticação por sessão/CSRF, BCrypt custo 12, rate limit, CRUD de tarefas e linha do tempo de recorrência para hábitos (`habit_schedule` e `habit_occurrence`).
- **KR-011 / KR-012 (`V3`–`V4`):** metas quantitativas, hidratação, exercícios físicos vinculados a metas compatíveis em transação única, painel de progresso, sequências (`streaks`) e anotações de dificuldades.
- **KR-013 / KR-014 (`V5`–`V6`):** tema escuro responsivo, revisão de segurança e qualidade, integridade de vínculos, validação em PostgreSQL descartável e perfil `hosting` preparado para TLS.
- **KR-016 (`V7`–`V9`, `V11`):** agenda híbrida e calendário Dia/Semana/Mês, estados explícitos (`PENDING`, `DONE`, `MISSED`, `CANCELLED`), motivos estruturados e histórico auditável (`activity_state_change` e `activity_schedule_change`), escopos de edição de hábitos, arraste na agenda e pontualidade de tarefas (`completed_at`).
- **KR-018 (`V10`):** cadastro por e-mail único com código de verificação de 6 dígitos (validade de 10 min, até 5 tentativas, cooldown de 60s), cliente SMTP TLS 1.2/1.3 nativo em JDK 21 e segredos protegidos fora do Git via DPAPI.
- **KR-019.1 (`V12`):** módulo **Minha Rotina** como tela inicial após login, cadastro unificado reutilizando `Task` e `Habit`, categorias/observações em tarefas, exclusão persistente de ocorrências (`deleted = true`) e progresso por categoria.
- **KR-017 e KR-020 (`V13`–`V14`, `main` em `e2780ef`):**
  - Correção de bugs em **Insights** (atividades `MISSED` hoje antes do horário programado, tarefas sem data agendada, mensagem de motivos e proteção defensiva em `ActivityHistory`).
  - Módulo **Diário** (`br.com.kairos.journal`: check-in de humor/energia 1–5 e revisão semanal), **Heatmap** mensal/anual (`/api/insights/heatmap`), recordes, categorias e correlação humor/energia.
  - **Recuperação de senha** por código de 6 dígitos no e-mail (`/api/auth/forgot-password` e `/api/auth/reset-password`).
  - **Treinos programados** integrados à Minha Rotina (`WorkoutPlan*`, `/api/workouts`), conclusão antecipada também para **hábitos**, botões `+50/+100/+250/+500 ml`, recorrência/janela de tempo em tarefas e redesign visual de **Metas**, **Progresso**, **Exercícios** e **Insights** (4 abas, Heatmap preservado).

### Práticas de engenharia reforçadas

- Diagnóstico real de operação local (identificação de PostgreSQL encerrado abruptamente via logs `postgres.log`/`web.log` e reinício seguro com `pg_ctl.exe`).
- Migrações Flyway aditivas e versionadas (`V1`–`V14`) preservando dados pessoais reais.
- Fluxo de prévia visual antes de implementar mudanças de UI e revisão de documentação viva antes de retomar em outro agente (ex.: Claude Code).
- Testes automatizados de integração HTTP (`TrackingHttpTest`, `RoutineKr0191HttpTest` etc.) e validação offline com Maven (`.\mvnw.cmd -o test`).

## 3. Próximos conhecimentos

- Variáveis e tipos de dados.
- Operadores.
- Entrada e saída de dados (`Scanner`).
- Estruturas condicionais.
- Estruturas de repetição.
- Criação e organização de novos métodos e escopo de variáveis.
- Depuração básica.

## 4. Critérios de avaliação

As avaliações de aprendizado considerarão:

- Compreensão dos conceitos.
- Raciocínio lógico.
- Autonomia.
- Organização e qualidade do código.
- Capacidade de resolver problemas.
- Aplicação de boas práticas.
- Capacidade de explicar decisões técnicas.

A conclusão de uma atividade não representa automaticamente o domínio dos conceitos envolvidos.

## 5. Privacidade das avaliações

Este documento público registra a evolução técnica e os conhecimentos trabalhados no projeto.

Notas individuais, dificuldades detalhadas, nível de ajuda recebido e avaliações pessoais poderão ser registrados separadamente em documentação privada.

## 6. Manutenção

Atualizar este documento após atividades relevantes, registrando os conceitos apresentados, conhecimentos demonstrados e assuntos que necessitam de revisão.

Não registrar conhecimentos como dominados sem avaliação suficiente.
# TIKADO — Status do Projeto

## 1. Identificação

| Informação | Valor |
|---|---|
| Projeto | TIKADO |
| Desenvolvedor | Gustavo Amaral |
| Última atualização | 19/12/2026 |
| Fase atual | 01 — Fundamentos de Java |
| Atividade atual | TK-003 |
| Etapa atual | Consolidação documental |
| Situação | TK-002 encerrada (`7703685` em `origin/main`); primeiro programa Java (`br.com.tikado.Main`) implementado, testado e preparado na Staging Area, aguardando publicação final da TK-003 |
| Fases concluídas | 0 de 12 |

## 2. Ambiente de desenvolvimento

| Componente | Configuração |
|---|---|
| Sistema operacional | Windows |
| IDE | IntelliJ IDEA |
| Linguagem | Java |
| JDK | Eclipse Temurin 21.0.13.1 |
| Build system | IntelliJ |
| Git | 2.56.1.windows.2 |
| Branch principal | main |
| Frameworks | Nenhum |
| Banco de dados | Não configurado |
| Repositório local | Inicializado |
| Repositório remoto | https://github.com/gustavoamaralv/tikado (origin/main) |
| Codificação do PROJECT_STATUS.md | UTF-8 verificada |

## 3. Histórico de atividades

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

Status: Em consolidação documental (implementação e avaliação concluídas; encerramento formal condicionado ao commit e push).

Checklist:

- [x] Diagnosticar e remover bloqueio residual `.git/index.lock` após investigação de processos Git, sem perda de alterações.
- [x] Criar o pacote `br.com.tikado` em `src/`.
- [x] Implementar a classe `Main.java` com o método `main`.
- [x] Compilar e executar o programa exibindo duas mensagens de boas-vindas no console.
- [x] Realizar teste intencional de erro de sintaxe (remoção de pontos e vírgulas), diagnosticar, corrigir e retestar.
- [x] Concluir avaliação conceitual e prática de aprendizado da atividade.
- [x] Preparar `src/br/com/tikado/Main.java` na Staging Area.
- [x] Consolidar a documentação da TK-003 no diretório de trabalho.
- [ ] Atualizar Staging Area com a documentação consolidada, realizar commit e publicar no GitHub (`git push`).

## 4. Estrutura atual

```text
tikado/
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
│           └── tikado/
│               └── Main.java
├── .gitignore
├── AGENTS.md
├── CHANGELOG.md
├── README.md
├── SECURITY.md
└── tikado.iml
```

Os arquivos de configuração local do IntelliJ e os artefatos de compilação (`out/`, `*.class`) estão excluídos do versionamento.

A pasta `src/` contém o pacote base `br.com.tikado` e o ponto de entrada inicial `Main.java` (atualmente preparado na Staging Area para o commit da TK-003).

## 5. Funcionalidades implementadas

Nenhuma funcionalidade de negócio foi implementada até o momento.

O projeto dispõe de um ponto de entrada inicial executável em console (`br.com.tikado.Main`), que exibe duas mensagens de boas-vindas (`"Bem-vindo ao TIKADO!"` e `"Pequenas ações. Grandes evoluções."`).

Ainda não existe interação com o usuário, persistência de dados ou versão oficialmente lançada.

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
| DT-012 | Adotar `br.com.tikado` como pacote raiz da aplicação Java. |

## 7. Segurança e privacidade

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

### Aplicação

- Aplicação executável: ponto de entrada inicial em console (`br.com.tikado.Main`), sem regras de negócio.
- Testes manuais realizados (TK-003): compilação e execução da classe `Main` confirmadas pelo desenvolvedor e verificadas em compilação isolada (`javac` / `java`), exibindo as duas mensagens de boas-vindas esperadas; teste negativo intencional de erro de sintaxe (remoção de `;`), diagnóstico da falha de compilação, correção e reteste bem-sucedido confirmados pelo desenvolvedor.
- Testes unitários: ainda inexistentes.
- Testes automatizados: ainda inexistentes.
- Build da aplicação: compilação Java 21 verificada sem erros.
- Code review de implementação: inspeção do arquivo `src/br/com/tikado/Main.java` preparado na Staging Area confirmou declaração correta de pacote, assinatura padrão do método `main`, legibilidade e codificação UTF-8.
- Agentes técnicos utilizados seletivamente para revisão, preparação das correções REV-001 a REV-006 e consolidações documentais diretamente no workspace local do IntelliJ IDEA. A implementação de `Main.java` foi realizada integralmente pelo desenvolvedor.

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
- Conclusão e aprovação na avaliação conceitual e prática da `TK-003`.

## 9. Controle de versões

| Item | Situação |
|---|---|
| Repositório local | Inicializado |
| Branch principal | main (vinculada e alinhada a origin/main no commit `7703685`) |
| Commits realizados | 2 (`99fee7a` e `7703685` publicados em `origin/main`) |
| Repositório remoto | Configurado (`https://github.com/gustavoamaralv/tikado`) |
| Publicação no GitHub | `TK-002` publicada (`7703685`); commit e push da `TK-003` pendentes |
| Staging Area atual | Somente `src/br/com/tikado/Main.java` preparado; documentos da `TK-003` no Working Directory |
| Versão oficialmente lançada | Nenhuma |

### Histórico da Staging Area e publicação inicial

Durante a preparação inicial, `git status` e `git diff --cached --stat` identificaram que os oito documentos haviam sido adicionados vazios à Staging Area e que o `.gitignore` ainda não era rastreado.

Após a aplicação do patch REV-001 a REV-006 e da revisão pré-publicação (DT-011), a Staging Area foi atualizada integralmente e o primeiro commit (`99fee7a`) registrou os nove arquivos com 1.522 inserções, seguido do primeiro `push` com vinculação da branch `main` a `origin/main`. A consolidação documental final da `TK-002` foi registrada e publicada no commit `7703685` (`docs: update project docs and mark transition to TK-003`).

Antes da preparação da `TK-003`, foi identificado um bloqueio residual `.git/index.lock` de origem exata desconhecida; após investigação para confirmar a ausência de processos Git em execução, o arquivo de bloqueio foi removido sem indícios de corrupção ou perda de alterações.

No estado atual da `TK-003`, apenas `src/br/com/tikado/Main.java` encontra-se preparado na Staging Area, enquanto os sete documentos atualizados nesta consolidação permanecem no diretório de trabalho (`Working Directory`), aguardando revisão do desenvolvedor, `git add`, `git commit` e `git push`.

### Codificação de caracteres

Foi identificada uma exibição incorreta de caracteres acentuados durante a leitura do PROJECT_STATUS.md pelo PowerShell.

A leitura correta foi confirmada utilizando:

```powershell
Get-Content docs/PROJECT_STATUS.md -Encoding UTF8
```

Não foi necessário modificar a codificação desse arquivo.

## 10. Riscos e pendências

| Item | Situação |
|---|---|
| Licença do projeto | Definida inicialmente (DT-011: direitos autorais reservados, sem licença aberta); reavaliação comercial futura pendente |
| Repositório remoto | Configurado (`https://github.com/gustavoamaralv/tikado`) |
| Primeiro commit e encerramento da TK-002 | Concluídos (`99fee7a` e `7703685` em `origin/main`, com fontes do ChatGPT sincronizadas) |
| Bloqueio residual `.git/index.lock` | Resolvido sem perda de alterações (origem exata desconhecida; monitorar eventual recorrência de fechamento abrupto de terminais ou processos Git da IDE) |
| Publicação da TK-003 (código e documentação) | Pendente de `git add` dos documentos atualizados, `git commit` e `git push` (`Main.java` já preparado na Staging Area) |
| Fontes do projeto ChatGPT | Sincronizadas até a `TK-002`; pendentes de atualização após a publicação da `TK-003` |
| Criação e revisão da documentação inicial | Concluídas |
| Avaliação de aprendizado da TK-002 | Concluída e aprovada |
| Avaliação conceitual e prática da TK-003 | Concluída e aprovada (confirmado pelo desenvolvedor) |
| Seção Estado atual do `SECURITY.md` | Atualizada na `TK-003` para registrar o programa inicial Java executável em console, sem funcionalidades de negócio, autenticação, persistência ou serviços externos |
| Armazenamento privado | Planejado |
| Segurança da aplicação | Ainda não implementada |
| MVP comercial | Ainda não definido |

## 11. Próxima atividade

Concluir a publicação da `TK-003` no GitHub para encerrá-la formalmente e iniciar a `TK-004 — Variáveis e dados de tarefas`.

Sequência prevista:

1. Revisar as alterações documentais no diretório de trabalho e confirmar `src/br/com/tikado/Main.java` na Staging Area.
2. Realizar `git add` (conforme estratégia de commit único ou separado definida pelo desenvolvedor), `git commit` e `git push` para `origin/main`.
3. Ressincronizar os documentos atualizados nas fontes do projeto ChatGPT.
4. Iniciar a `TK-004 — Variáveis e dados de tarefas` (declaração de variáveis, tipos de dados em Java e representação inicial de informações de tarefas no console).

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
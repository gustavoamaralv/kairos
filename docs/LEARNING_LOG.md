# TIKADO — Registro de Aprendizado

## 1. Objetivo

Documentar a evolução técnica do desenvolvedor durante a construção do TIKADO, registrando conceitos estudados, atividades práticas e conhecimentos demonstrados.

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

Status: Concluída técnica e educacionalmente (encerramento formal condicionado à publicação da consolidação documental final).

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

Conhecimentos demonstrados (em avaliação acompanhada, sem presunção de autonomia plena):

- Compreensão do papel distinto entre Working Directory, Staging Area, histórico local (commit) e repositório remoto (origin e upstream).
- Compreensão da função preventiva do .gitignore e da necessidade de manter credenciais e dados pessoais fora do controle de versões público.
- Compreensão da importância da codificação UTF-8 para preservação e exibição correta de caracteres acentuados.
- Compreensão da diferença entre tornar um repositório público para portfólio e conceder licença de código aberto (reserva de direitos autorais).
- Compreensão da finalidade da documentação viva e da rastreabilidade de decisões técnicas no projeto.

Conhecimentos em consolidação ou ainda não avaliados:

- Autonomia prática na execução independente dos comandos Git e diagnóstico de estados do repositório sem orientação.
- Aplicação autônoma da verificação de codificação UTF-8 em diferentes ambientes e terminais.
- Programação Java.
- Raciocínio lógico aplicado ao sistema.
- Implementação de funcionalidades.
- Testes de software.

## 3. Próximos conhecimentos

- Estrutura de um programa Java.
- Execução de código.
- Variáveis e tipos de dados.
- Operadores.
- Entrada e saída de dados.
- Condicionais.
- Estruturas de repetição.
- Métodos.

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
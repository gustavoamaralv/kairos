# KAIROS

**Faça o tempo ter propósito.**

Sistema de gestão de hábitos, tarefas, metas e rotina pessoal, desenvolvido progressivamente com Java e boas práticas de engenharia de software.

## Status do projeto

Na **Visão Geral**, alterne entre **Dia**, **Semana** e **Mês** e filtre tarefas e hábitos. Selecione um horário na grade diária ou semanal para preencher o formulário de tarefa ou abra um bloco para acessar as ações da atividade. Hidratação e Progresso de hoje ficam acima do calendário. Tarefas sem horário ou data continuam disponíveis no módulo **Tarefas**.

[Design System e navegação da KR-013.1](docs/DESIGN_SYSTEM.md)

Gustavo aprovou o calendário integrado, o menu contextual e os estados, motivos e histórico de atividades (`KR-016.4`). O protótipo de console da fase de fundamentos de Java está em `src/br`. [Status e evidências](docs/PROJECT_STATUS.md)

## Sobre o projeto

O KAIROS (nome provisório do produto, anteriormente denominado TIKADO) tem como objetivo auxiliar pessoas na organização de suas rotinas, no acompanhamento de hábitos e na evolução de suas metas pessoais.

O projeto também possui caráter educacional, acompanhando a evolução do desenvolvedor desde os fundamentos de programação até a construção de uma aplicação completa.

## Objetivos

- Aplicar conhecimentos de programação e engenharia de software.
- Desenvolver uma aplicação funcional, segura e sustentável.
- Construir um portfólio de desenvolvimento backend Java.
- Preparar o sistema para uso cotidiano e possível evolução comercial.

## MVP web

- Tela inicial com login, criação de conta por e-mail único com confirmação por código de 6 dígitos, **recuperação de senha** por código no e-mail (`/api/auth/forgot-password` e `/api/auth/reset-password`) e suporte preservado às contas provisionadas pelo terminal.
- Navegação responsiva com **Minha rotina** (hidratação rápida `+50/+100/+250/+500 ml`), Visão geral, Tarefas (com recorrência e janela de tempo), Hábitos, Metas (questionário guiado em 4 passos com resumo ao vivo), Progresso (dashboard com KPIs, evolução diária, categorias e metas), Hidratação, Exercícios (treinos programados sincronizados à Minha Rotina), **Diário** (check-in de humor/energia e revisão semanal) e **Insights** (4 abas: *Resumo · Dificuldades e Motivos · Heatmap · Humor e Energia*, filtros de 7, 30 e 90 dias, recordes, categorias e sugestões locais).
- Conclusão antecipada com confirmação e selo **`Concluída antecipadamente`** para **tarefas e hábitos**, mantendo a atividade visível na data programada.
- Criação, edição, exclusão, conclusão, reabertura e reagendamento (inclusive por arraste no calendário, com histórico) de tarefas com data opcional, horário, duração, anotações e filtros.
- Gerenciamento de hábitos recorrentes (diários ou em dias específicos da semana), com três escopos de edição de programação, categoria personalizável, data de início, pausa, retomada e arquivamento.
- Rotina diária e tarefas com estados pendente, realizado, não realizado (com motivo e observação opcionais) e cancelado, consulta a datas anteriores, histórico individual de transições e de reagendamentos e isolamento integral por conta.

## Funcionalidades planejadas

- [x] Gerenciamento de tarefas e rotina diária.
- [x] Gerenciamento de hábitos recorrentes e histórico individual.
- [x] Metas quantitativas, hidratação e exercícios físicos (KR-011).
- [x] Dashboard, histórico consolidado, sequências e anotações de dificuldades (KR-012).
- [x] Tema escuro, navegação responsiva e agenda diária (KR-013).
- [x] Qualidade, auditoria e segurança para operação ampliada (KR-014).
- [ ] Diário rápido, revisão semanal e evolução de Insights (`V13` implementado e em uso local; aguardando ajustes finos pós-teste).
- [ ] Recuperação de senha, treinos programados (`V14`), conclusão antecipada de hábitos e redesign de Metas/Progresso/Exercícios/Insights (implementados e em uso local; aguardando ajustes finos pós-teste).
- [ ] Hospedagem, HTTPS e operação fora do ambiente local (KR-015 — suspensa).
- [ ] Notificações, lembretes e assistente inteligente (fases futuras).

## Tecnologias atuais

| Tecnologia | Finalidade |
|---|---|
| Java 21 LTS | Linguagem de programação |
| Spring Boot 4.2.1, Spring Security e Spring Data JPA | API REST, sessão e acesso a dados |
| PostgreSQL e Flyway | Banco persistente e migrações versionadas |
| HTML, CSS e JavaScript | Interface web |
| Maven Wrapper e JUnit | Build e testes |
| IntelliJ IDEA | Ambiente de desenvolvimento |
| Git | Controle de versões |

## Executar localmente

1. Use JDK 21 e um PostgreSQL com banco vazio dedicado ao KAIROS e usuário próprio com permissão para criar e alterar objetos no esquema da aplicação. Configure `KAIROS_DB_URL` (exemplo `jdbc:postgresql://127.0.0.1:5432/kairos`), `KAIROS_DB_USER` e `KAIROS_DB_PASSWORD` no ambiente local. Mantenha a senha fora do Git e do histórico do terminal.
2. Empacote e crie a primeira conta em um terminal interativo. O Flyway aplica a migração inicial. O provisionamento pede a senha sem eco e encerra ao terminar.

   ```powershell
   .\mvnw.cmd verify
   java -jar target/kairos-0.1.0-SNAPSHOT.jar --spring.profiles.active=provision
   ```

3. Inicie o servidor e abra <http://127.0.0.1:8080>. No ambiente local Windows já preparado com `data\kairos-local\kairos.cmd`, utilize `.\kairos.cmd smtp` uma vez para configurar o envio privado de códigos (DPAPI fora do Git) e `.\kairos.cmd` para iniciar no dia a dia.

   ```powershell
   .\kairos.cmd
   ```

Em Linux ou macOS, use `sh ./mvnw verify`. A suíte HTTP usa porta aleatória e H2 em memória por padrão. Para repetir contra PostgreSQL, aponte `KAIROS_TEST_DB_URL`, `KAIROS_TEST_DB_USER` e `KAIROS_TEST_DB_PASSWORD` para um banco de testes vazio e exclusivo. Use um banco limpo a cada rodada, pois a suíte cria contas fictícias fixas.

## Segurança e privacidade

Este repositório não deverá armazenar credenciais, informações pessoais sensíveis ou dados reais de usuários.

O MVP escuta no loopback para uso local. O perfil `hosting` prepara TLS e o cookie seguro. A futura infraestrutura requer validação própria. [Política de segurança](SECURITY.md) · [Operação segura](docs/SECURITY_OPERATIONS.md)

## Metodologia

Gustavo Amaral conduz a visão do produto, os requisitos e as regras de negócio, toma decisões arquiteturais em colaboração com IA, gerencia os agentes e revisa e valida as entregas. Desde a KR-009.1, agentes de IA realizam a maior parte da implementação e da validação automatizada dentro do escopo autorizado. O registro de aprendizado e as decisões anteriores continuam disponíveis.

## Documentação

- [Visão do produto](docs/PRODUCT.md)
- [Roadmap de desenvolvimento](docs/ROADMAP.md)
- [Status do projeto](docs/PROJECT_STATUS.md)
- [Arquitetura](ARCHITECTURE.md)
- [Continuidade](docs/HANDOFF.md)
- [Registro de aprendizado](docs/LEARNING_LOG.md)
- [Diretrizes para agentes de IA](AGENTS.md)
- [Política de segurança](SECURITY.md)
- [Histórico de alterações](CHANGELOG.md)

## Licença

Todos os direitos autorais reservados. Este repositório é público para fins educacionais e de portfólio, sem concessão de licença de código aberto inicialmente.

O uso, a cópia, a modificação ou a redistribuição deste projeto sem autorização expressa do autor não são permitidos, podendo o modelo de licenciamento ser reavaliado futuramente conforme a evolução e possível comercialização do produto.

## Autor

**Gustavo Amaral**

Estudante de Engenharia de Software e desenvolvedor em formação, com foco em desenvolvimento backend Java.

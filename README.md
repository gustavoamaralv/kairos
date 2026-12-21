# KAIROS

**Faça o tempo ter propósito.**

Sistema de gestão de hábitos, tarefas, metas e rotina pessoal, desenvolvido progressivamente com Java e boas práticas de engenharia de software.

## Status do projeto

Na KR-013.2, escolha um horário na agenda ou use **+ Nova tarefa**. Os grupos **Sem horário** e **Tarefas sem data** separam as pendências do dia das tarefas ainda não agendadas. Abra **Resumos e ações rápidas** para consultar os demais módulos.

[Design System e navegação da KR-013.1](docs/DESIGN_SYSTEM.md)

MVP web local em evolução contínua: a KR-009 (autenticação e tarefas, `17a4fbd`) e a KR-010 (hábitos recorrentes, rotina diária e histórico individual) estão concluídas na `main`. O protótipo de console da fase de fundamentos de Java está em `src/br`. [Status e validações pendentes](docs/PROJECT_STATUS.md)

## Sobre o projeto

O KAIROS (nome provisório do produto, anteriormente denominado TIKADO) tem como objetivo auxiliar pessoas na organização de suas rotinas, no acompanhamento de hábitos e na evolução de suas metas pessoais.

O projeto também possui caráter educacional, acompanhando a evolução do desenvolvedor desde os fundamentos de programação até a construção de uma aplicação completa.

## Objetivos

- Aplicar conhecimentos de programação e engenharia de software.
- Desenvolver uma aplicação funcional, segura e sustentável.
- Construir um portfólio de desenvolvimento backend Java.
- Preparar o sistema para uso cotidiano e possível evolução comercial.

## MVP web

- Login e logout com contas provisionadas pelo terminal.
- Navegação responsiva com Visão geral, Minha rotina, Tarefas, Hábitos, Metas, Hidratação, Exercícios e Progresso.
- Criação, edição, exclusão, conclusão e reabertura de tarefas com data opcional, horário, duração, anotações e filtros.
- Gerenciamento de hábitos recorrentes (diários ou em dias específicos da semana), com categoria personalizável, data de início, pausa, retomada e arquivamento.
- Rotina diária com consulta a datas anteriores, estados pendente/realizado/não realizado, histórico individual e isolamento integral por conta.

## Funcionalidades planejadas

- [x] Gerenciamento de tarefas e rotina diária.
- [x] Gerenciamento de hábitos recorrentes e histórico individual.
- [x] Metas quantitativas, hidratação e exercícios físicos (KR-011, na branch da entrega).
- [x] Dashboard, histórico consolidado, sequências e anotações de dificuldades (KR-012).
- [ ] Redesign em tema escuro, identidade moderna e reorganização da experiência do usuário (KR-013).
- [ ] Qualidade, auditoria e segurança para operação ampliada (KR-014).
- [ ] Hospedagem, HTTPS e operação fora do ambiente local (KR-015).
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

3. Inicie o servidor e abra <http://127.0.0.1:8080>.

   ```powershell
   java -jar target/kairos-0.1.0-SNAPSHOT.jar
   ```

Em Linux ou macOS, use `sh ./mvnw verify`. A suíte HTTP usa porta aleatória e H2 em memória por padrão. Para repetir contra PostgreSQL, aponte `KAIROS_TEST_DB_URL`, `KAIROS_TEST_DB_USER` e `KAIROS_TEST_DB_PASSWORD` para um banco de testes vazio e exclusivo. Use um banco limpo a cada rodada, pois a suíte cria contas fictícias fixas.

## Segurança e privacidade

Este repositório não deverá armazenar credenciais, informações pessoais sensíveis ou dados reais de usuários.

O MVP escuta no loopback para uso local. Qualquer acesso fora desse ambiente exige validação própria de HTTPS, cookie seguro, operação e proteção de dados. Consulte a [política de segurança](SECURITY.md).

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

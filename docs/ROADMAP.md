# KAIROS — Roadmap de Desenvolvimento

## 1. Objetivo

Orientar o desenvolvimento progressivo do KAIROS (anteriormente denominado TIKADO), conciliando a construção de um produto funcional com o aprendizado de programação e engenharia de software.

Cada fase deverá acrescentar conhecimentos técnicos e funcionalidades ao sistema, respeitando o nível de aprendizado do desenvolvedor.

## 2. Prioridade até 31/12/2026

31/12/2026 é a data-alvo de consolidação do MVP web para uso pessoal. A KR-009 foi concluída e publicada na `main` (`17a4fbd`). O plano incremental até 31/12/2026 está organizado nas seguintes entregas:

1. **KR-009 — Base web, autenticação e tarefas (concluída em `17a4fbd`).** Provisionamento local, sessão, CSRF, limitação de login, isolamento por conta, CRUD/conclusão/reabertura de tarefas e interface responsiva.
2. **KR-010 — Hábitos e rotinas recorrentes (concluída após aceitação funcional inicial).** Cadastro, edição, pausa, retomada e arquivamento de hábitos diários ou semanais, preservação das ocorrências programadas ou registradas até o dia atual em alterações de recorrência, pausas e arquivamentos, rotina diária integrada às tarefas, estados por data, histórico individual e fuso `America/Sao_Paulo`.
3. **KR-011 — Metas, hidratação e exercícios.** Metas quantitativas, acompanhamento de consumo de água e registro de exercícios físicos.
4. **KR-012 — Dashboard, histórico e indicadores.** Visão consolidada de progresso, sequências e histórico comparativo.
5. **KR-013 — Design e experiência do usuário.** Redesign com tema escuro de fundo preto, superfícies em tons escuros e roxos, identidade visual moderna e melhoria significativa da organização das informações e da experiência do usuário nos fluxos cotidianos, mantendo responsividade e acessibilidade (direcionamento definido por Gustavo após validação funcional da KR-010).
6. **KR-014 — Qualidade e segurança.** Revisão aprofundada de testes, regressão, auditoria de segurança, dependências e privacidade.
7. **KR-015 — Hospedagem.** Suspensa. O KAIROS segue exclusivamente local.
8. **KR-016.1 — Agenda diária híbrida.** Refinamento da tela Hoje com linha do tempo e painel diário. Aceitação funcional e visual concluída.
9. **KR-016.2 — Calendário integrado.** Dia, semana e mês com navegação, filtros e ações existentes. Aprovada.
10. **KR-016.2A — Escala temporal do calendário.** Correção da posição, da altura e das sobreposições nas grades diária e semanal. Aprovada.
11. **KR-016.2B — Espaço da Visão Geral.** Calendário em largura integral e resumos compactos acima da grade. Aprovada.
12. **KR-016.3 — Menu contextual de atividades.** Aprovada funcional e visualmente.
13. **KR-016.4 — Estados, motivos e histórico de atividades.** Publicada em `2e85373`. Atualização pessoal para V7 confirmada por Gustavo após restauração e verificação do backup. Aprovada funcionalmente (estados explícitos, motivos estruturados, observações opcionais, histórico individual e consistência dos indicadores; dashboard agregado de motivos consolidado na `KR-017`).
14. **Reagendamento no calendário.** Planejado com arrastar e soltar, observação opcional e escolha explícita entre reagendar uma ocorrência individual ou alterar a recorrência de um hábito.
15. **KR-016.5 — Escopos de edição de hábitos recorrentes.** Planejada para incluir as opções *Apenas esta ocorrência*, *Esta e as próximas ocorrências* e *Todas as ocorrências*, articulada ao reagendamento no calendário e à futura migração V8.
16. **KR-016.6 — Conclusão antecipada e pontualidade de tarefas (suspensa até a estabilização da KR-018).** Planejada para registrar a conclusão real de tarefas (inclusive em datas futuras) preservando a data programada, identificar conclusões antecipadas, no prazo e atrasadas sem novos estados desnecessários, permitir reabertura sem dupla contabilização e restringir a antecipação inicialmente a tarefas.
17. **KR-017 — Menu Insights (suspensa até a estabilização da KR-018).** Planejado com filtros por semana, mês e 90 dias, taxa de conclusão, atividades não realizadas, tarefas antecipadas, frequência de todos os motivos de não realização, ranking de atividades com maior dificuldade, identificação de padrões comportamentais e sugestões personalizadas baseadas inicialmente em regras Java locais (sem APIs externas), preparando evolução futura para assistente conversacional com IA e proteção dos dados pessoais. Requer solicitar o protótipo visual completo aprovado no ChatGPT antes da implementação de interface ([Design System](DESIGN_SYSTEM.md)).
18. **KR-018 — Estabilização e acesso pessoal (consolidada e publicada na `main` junto à `KR-016.5A/B/C`; atualização pessoal pronta via `kairos.cmd`).** Suspensão temporária de novas funcionalidades para disponibilizar versão estável de uso diário exclusivamente local, consolidando `KR-016.5A/B/C` (`V8` e `V9`) e `V10`: tela inicial com login, cadastro e confirmação de e-mail; cadastro com e-mail único, senha e código de verificação de 6 dígitos (validade de 10 minutos, uso único, limite de 5 tentativas e cooldown de reenvio de 60 segundos, sem ativar contas não verificadas); login por e-mail para novas contas preservando acesso e registros de contas antigas; isolamento integral por conta autenticada; persistência em PostgreSQL após encerramento e reinicialização; configuração privada de e-mail fora do Git e inicialização local reutilizando o launcher existente.

### Funcionalidades futuras registradas (suspensas até a consolidação da estabilização)

Com o roadmap anterior integralmente preservado e novas implementações suspensas até a estabilização para uso diário local (`KR-018`), ficam registradas para evolução posterior:

1. **Acompanhamento e gerenciamento de tarefas e hábitos** (evoluções contínuas de fluxo, conclusão real/pontualidade da `KR-016.6` e gestão integrada da rotina).
2. **Heatmaps mensais e anuais de consistência** para visualização rápida da regularidade ao longo do tempo.
3. **Insights por categoria, recordes, dificuldades e correlações com humor e energia** (articulados à evolução do módulo `KR-017`).
4. **Diário rápido e revisão diária/semanal com ajustes de metas** para reflexão periódica e calibração da rotina.

## 3. Fases do planejamento original

As 12 fases abaixo registram o plano de aprendizado iniciado como TIKADO. A execução do produto segue a prioridade da seção 2.

### Fase 01 — Fundamentos de Java

Status: Em andamento.

Conhecimentos:

- [x] Estrutura de um programa Java (introduzida e praticada na TK-003; em consolidação contínua ao longo da fase).
- [ ] Variáveis e tipos de dados.
- [ ] Operadores.
- [ ] Entrada e saída de dados.
- [ ] Scanner.
- [ ] Estruturas condicionais.
- [ ] Estruturas de repetição.
- [ ] Métodos.
- [ ] Escopo de variáveis.
- [ ] Depuração básica.

Entrega esperada: primeira versão de um gerenciador de tarefas executado pelo terminal.

### Fase 02 — Programação Orientada a Objetos

Status: Pendente.

Conhecimentos:

- [ ] Classes e objetos.
- [ ] Atributos e comportamentos.
- [ ] Construtores.
- [ ] Encapsulamento.
- [ ] Modificadores de acesso.
- [ ] Enums.
- [ ] Arrays e coleções.
- [ ] ArrayList.
- [ ] Composição.
- [ ] Herança e polimorfismo.
- [ ] Interfaces.

Entrega esperada: gerenciamento de tarefas e hábitos utilizando objetos e coleções.

### Fase 03 — Regras de negócio

Status: Pendente.

Conhecimentos:

- [ ] Modelagem de regras de negócio.
- [ ] Datas e horários com Java Time.
- [ ] Validação de dados.
- [ ] Tratamento de exceções.
- [ ] Cálculos de progresso.
- [ ] Metas quantitativas.
- [ ] Sequências de dias.
- [ ] Estados de tarefas e hábitos.

Entrega esperada: acompanhamento de tarefas, hábitos, consumo de água, exercícios e metas.

### Fase 04 — Arquitetura de software

Status: Pendente.

Conhecimentos:

- [ ] Organização de pacotes.
- [ ] Separação de responsabilidades.
- [ ] Modularização.
- [ ] Refatoração.
- [ ] Clean Code.
- [ ] Princípios SOLID.
- [ ] Acoplamento e coesão.
- [ ] Introdução a padrões de projeto.

Entrega esperada: aplicação organizada, legível e preparada para receber novas funcionalidades.

### Fase 05 — Testes de software

Status: Pendente.

Conhecimentos:

- [ ] Fundamentos de testes.
- [ ] Testes manuais.
- [ ] Maven e gerenciamento de dependências.
- [ ] JUnit.
- [ ] Testes unitários.
- [ ] Cenários positivos e negativos.
- [ ] Testes de regressão.
- [ ] Cobertura de testes.
- [ ] Depuração.
- [ ] Uso seletivo de agentes para testes automatizados.

Entrega esperada: regras de negócio verificadas por testes automatizados.

### Fase 06 — Banco de dados

Status: Pendente.

Conhecimentos:

- [ ] Fundamentos de bancos de dados.
- [ ] Bancos relacionais.
- [ ] PostgreSQL.
- [ ] SQL.
- [ ] Tabelas e relacionamentos.
- [ ] Chaves primárias e estrangeiras.
- [ ] Operações CRUD.
- [ ] Normalização.
- [ ] JDBC.
- [ ] Transações.
- [ ] Persistência de dados.

Entrega esperada: armazenamento permanente de tarefas, hábitos, metas e registros.

### Fase 07 — APIs REST e Spring Boot

Status: Pendente.

Conhecimentos:

- [ ] Arquitetura cliente-servidor.
- [ ] Protocolo HTTP.
- [ ] JSON.
- [ ] APIs REST.
- [ ] Spring Boot.
- [ ] Controllers.
- [ ] Services.
- [ ] Repositories.
- [ ] DTOs.
- [ ] JPA e Hibernate.
- [ ] Validação de requisições.
- [ ] Tratamento de erros.
- [ ] Testes de integração.
- [ ] Documentação de APIs.

Entrega esperada: backend funcional disponibilizando operações por meio de uma API REST.

Restrições de segurança desta fase:

- Manter a API em ambiente controlado de desenvolvimento, sem acesso público.
- Utilizar exclusivamente dados fictícios.
- Condicionar a disponibilização pública da aplicação à implementação e validação dos controles de segurança aplicáveis, conforme SECURITY.md (incluindo autenticação e autorização quando necessárias).
- A publicação do código-fonte no GitHub não autoriza a disponibilização da aplicação em produção.

### Fase 08 — Segurança

Status: Pendente.

Conhecimentos:

- [ ] Fundamentos de segurança de aplicações.
- [ ] Autenticação e autorização.
- [ ] Armazenamento seguro de senhas.
- [ ] Spring Security.
- [ ] Controle de acesso.
- [ ] Isolamento de dados entre usuários.
- [ ] Proteção de credenciais.
- [ ] Vulnerabilidades comuns.
- [ ] Privacidade e fundamentos da LGPD.
- [ ] Testes e revisões de segurança.

Entrega esperada: sistema com contas individuais e acesso protegido aos dados.

### Fase 09 — Frontend e UX/UI

Status: Pendente.

Conhecimentos:

- [ ] Fundamentos de UX e UI.
- [ ] Identidade visual.
- [ ] Prototipação.
- [ ] Design System.
- [ ] HTML.
- [ ] CSS.
- [ ] JavaScript.
- [ ] Componentes de interface.
- [ ] Responsividade.
- [ ] Acessibilidade.
- [ ] Formulários.
- [ ] Consumo de APIs.

Entrega esperada: interface web responsiva e intuitiva.

A utilização de frameworks frontend será avaliada nesta fase.

Gustavo sinalizou a complexidade dos indicadores para tratamento na **KR-013**. A agenda passou a ocupar o centro da página inicial. Refinamentos adicionais dos indicadores ficam no backlog.

### Fase 10 — Integrações e funcionalidades avançadas

Status: Pendente.

Conhecimentos e funcionalidades:

- [ ] Integração entre frontend e backend.
- [ ] Painel de acompanhamento.
- [ ] Indicadores de progresso.
- [ ] Gráficos e histórico.
- [ ] Barra ajustável de consumo de água.
- [ ] Sequências de dias atingindo metas.
- [ ] Anotações sobre dificuldades.
- [ ] Notificações e lembretes.
- [ ] Testes de ponta a ponta.
- [ ] Avaliação de usabilidade.

Entrega esperada: aplicação integrada e funcional para uso cotidiano, condicionada à validação de segurança e qualidade.

### Fase 11 — Inteligência artificial

Status: Pendente.

Conhecimentos:

- [ ] Fundamentos de integração com modelos de IA.
- [ ] Consumo de APIs de inteligência artificial.
- [ ] Engenharia de prompts.
- [ ] Gerenciamento de contexto.
- [ ] Análise de hábitos e registros.
- [ ] Privacidade no processamento de informações.
- [ ] Controle de custos.
- [ ] Avaliação da qualidade das respostas.
- [ ] Limitações e riscos da inteligência artificial.

Entrega esperada: assistente inteligente capaz de sugerir melhorias na rotina com base nos registros autorizados pelo usuário.

### Fase 12 — DevOps, publicação e produto

Status: Pendente.

Conhecimentos:

- [ ] Docker.
- [ ] Configuração de ambientes.
- [ ] CI/CD.
- [ ] GitHub Actions.
- [ ] Hospedagem.
- [ ] HTTPS.
- [ ] Logs e monitoramento.
- [ ] Backups e recuperação de dados.
- [ ] Desempenho e escalabilidade.
- [ ] Gestão de versões.
- [ ] Licenciamento.
- [ ] Validação comercial.
- [ ] Avaliação de aplicativo mobile.

Entrega esperada: aplicação publicada em ambiente seguro e preparada para avaliação comercial.

## 4. Práticas contínuas

Durante todas as fases:

- Utilizar Git e GitHub.
- Manter documentação atualizada.
- Revisar código.
- Aplicar boas práticas.
- Realizar testes proporcionais à complexidade.
- Considerar segurança e privacidade.
- Registrar decisões técnicas.
- Avaliar o aprendizado.
- Utilizar agentes de IA para a maior parte da implementação autorizada, com revisão e validação do desenvolvedor.
- Preservar a autoria e autonomia do desenvolvedor.

## 5. Atividades iniciais

| ID | Atividade | Status |
|---|---|---|
| TK-000 | Definição do projeto | Concluída |
| TK-001 | Criação do projeto Java | Concluída |
| TK-002 | Configuração do Git, GitHub e documentação inicial | Concluída (`7703685`) |
| TK-003 | Primeiro programa Java | Concluída (`d83de75`) |
| TK-004 | Variáveis e dados de tarefas | Evoluída na implementação local em curso |
| TK-005 | Interação com o usuário | Evoluída na implementação local em curso |
| TK-006 | Condicionais e validações | Em evolução junto ao menu interativo |
| TK-007 | Menu interativo e estrutura inicial de tarefas | Em andamento (atividade a ser retomada após fechamento da `TK-008`, com pendências técnicas preservadas) |
| TK-008 | Renomeação integral do projeto TIKADO para KAIROS | Em consolidação final (código, pacotes, diretório local e repositório GitHub migrados; pendentes revisão final, sincronização ChatGPT, commit e push) |
| KR-009 | Planejada originalmente para consolidar o console. Retomada para consolidar a entrega web da KR-009.1 | Concluída e publicada na `main` (`17a4fbd`) |
| KR-009.1 | MVP web para uso pessoal | Concluída e consolidada na KR-009 (`17a4fbd`) |
| KR-010 | Hábitos e rotinas recorrentes (no planejamento histórico inicial era a versão em terminal, sucedida pelo MVP web) | Concluída e integrada à `main` após aceitação funcional inicial |
| KR-011 | Metas, hidratação e exercícios | Concluída e publicada na `main` (`07c818a`) |
| KR-012 | Dashboard, histórico e indicadores | Concluída com aceitação funcional inicial e instância local validada |
| KR-013 | Design e experiência do usuário (tema escuro com fundo preto, superfícies escuras e roxas, identidade moderna e reorganização da informação/UX) | Concluída com aceitação funcional e visual inicial. Refinamentos de UX no backlog |
| KR-014 | Qualidade e segurança | Validação integrada concluída e atualização pessoal confirmada |
| KR-015 | Hospedagem | Suspensa |
| KR-016.1 | Agenda diária híbrida | Concluída, com aprovação funcional e visual e instância local verificada |
| KR-016.2 | Calendário integrado | Aprovada e validada |
| KR-016.2A | Escala temporal do calendário | Aprovada e validada |
| KR-016.2B | Espaço da Visão Geral | Aprovada e validada |
| KR-016.3 | Menu contextual de atividades | Aprovada funcional e visualmente |
| KR-016.4 | Estados, motivos e histórico de atividades | Publicada em `2e85373`. Atualização pessoal para V7 confirmada por Gustavo. |
| KR-016.5 | Escopos de edição de hábitos recorrentes e reagendamento no calendário | Consolidada e publicada na `main` (`V8` e `V9`) junto à `KR-018` |
| KR-016.6 | Conclusão antecipada e registro de conclusão real de tarefas (pontualidade derivada sem novos estados e sem dupla contabilização) | Planejada (suspensa até a estabilização em uso pessoal) |
| KR-017 | Menu Insights (filtros semana/mês/90 dias, frequência de motivos, ranking de dificuldades, padrões e sugestões por regras Java locais; solicitar protótipo completo aprovado antes da UI) | Planejada (suspensa até a estabilização em uso pessoal) |
| KR-018 | Estabilização e acesso pessoal (tela inicial com login/cadastro/verificação por código, login por e-mail preservando contas legadas, isolamento, persistência em PostgreSQL, SMTP privado fora do Git e inicialização local) | Consolidada e publicada na `main` (`V10`); roteiros privados prontos para atualização da instância pessoal |
| Backlog pós-KR-018 | 1. Acompanhamento e gerenciamento de tarefas e hábitos; 2. Heatmaps mensais e anuais de consistência; 3. Insights por categoria, recordes, dificuldades e correlações com humor e energia; 4. Diário rápido e revisão diária/semanal com ajustes de metas | Registradas como funcionalidades futuras (suspensas até a estabilização) |

Os identificadores históricos `TK-000` a `TK-008` são preservados para rastreabilidade do histórico do projeto. A partir da conclusão da `TK-008`, todas as novas atividades passam a utilizar o prefixo `KR` (ex.: `KR-009`, `KR-010`). A `TK-007` permanece com seu identificador original até sua conclusão formal, pois já se encontrava em andamento no momento da migração.

As atividades futuras serão detalhadas conforme o avanço do projeto.

## 6. Critérios de conclusão

Uma atividade será considerada concluída após atender aos critérios aplicáveis:

- Compreensão dos conceitos.
- Implementação no escopo autorizado, com revisão do desenvolvedor.
- Revisão técnica.
- Execução e testes.
- Correção de problemas identificados.
- Anotações relevantes.
- Avaliação de aprendizado.
- Atualização da documentação.
- Registro de versão conforme autorização e fluxo da atividade.

## 7. Manutenção do roadmap

Este documento deverá acompanhar a evolução real do projeto.

Novas atividades, tecnologias e funcionalidades poderão ser incorporadas mediante justificativa técnica.

Não serão estabelecidos prazos rígidos que comprometam o aprendizado, a segurança ou a qualidade do software.

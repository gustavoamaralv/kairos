# KAIROS — Visão do Produto

## 1. Identificação

- Produto: KAIROS (nome provisório; anteriormente denominado TIKADO)
- Desenvolvedor: Gustavo Amaral
- Segmento: gestão de hábitos, rotina e produtividade pessoal.
- Status: desenvolvimento inicial.
- Licenciamento inicial: repositório público com direitos autorais reservados, sem licença de código aberto.
- Slogan principal: Faça o tempo ter propósito.

## 2. Visão do produto

O KAIROS é um sistema de gestão pessoal que busca auxiliar usuários na organização de suas rotinas, no desenvolvimento de hábitos e no acompanhamento de metas.

O produto pretende ir além de uma lista de tarefas, permitindo que o usuário compreenda suas dificuldades, identifique padrões de comportamento e encontre oportunidades de melhoria.

## 3. Problemas que o produto pretende resolver

- Dificuldade de organizar a rotina diária.
- Falta de consistência na realização de hábitos.
- Dificuldade de acompanhar metas pessoais.
- Falta de visibilidade sobre o próprio progresso.
- Dificuldade de identificar os motivos pelos quais determinadas tarefas não são realizadas.
- Informações de produtividade distribuídas em diferentes ferramentas.

## 4. Objetivos do projeto

### Educacionais

- Aprender desenvolvimento de software de ponta a ponta.
- Desenvolver conhecimentos em backend Java.
- Aplicar conceitos de arquitetura, segurança, testes e boas práticas.
- Construir um portfólio público com evolução documentada.

### Funcionais

- Centralizar tarefas, hábitos e metas.
- Facilitar a organização da rotina.
- Permitir o acompanhamento do progresso individual.
- Auxiliar na identificação de dificuldades e oportunidades de melhoria.

### Comerciais

- Desenvolver um produto sustentável e preparado para evolução.
- Avaliar sua utilização por diferentes perfis de usuários.
- Possibilitar futura comercialização.

## 5. Público-alvo preliminar

- Pessoas que desejam organizar sua rotina.
- Estudantes.
- Profissionais.
- Pessoas interessadas em desenvolver hábitos e acompanhar metas.
- Usuários que buscam melhorar sua organização pessoal.

O público-alvo comercial deverá ser validado futuramente.

## 6. Funcionalidades planejadas

### Gestão de tarefas e rotina

- Cadastrar, editar e excluir tarefas.
- Planejar tarefas com data e horário opcionais. A agenda diária reúne tarefas e ocorrências de hábitos sem alterar a recorrência. Concluir ou reabrir uma tarefa mantém a data planejada.
- Permitir a conclusão antecipada de tarefas programadas para datas futuras, preservando a data programada e registrando a conclusão real. Classificar conclusões antecipadas, no prazo e atrasadas por derivação temporal, sem criar estados persistidos desnecessários, permitindo reabertura sem dupla contabilização (antecipação restrita inicialmente a tarefas).
- Definir horários personalizados.
- Visualizar tarefas diárias.
- Marcar tarefas como concluídas.
- Acompanhar o progresso diário.

### Gestão de hábitos e metas

- Cadastrar hábitos personalizados.
- Definir metas individuais.
- Registrar o progresso das metas.
- Acompanhar a frequência de realização dos hábitos.

### Consumo de água

- Definir uma meta diária personalizada.
- Registrar a quantidade de água consumida.
- Visualizar o progresso por meio de uma barra ajustável.

### Exercícios físicos

- Registrar a realização de exercícios físicos.
- Acompanhar a frequência das atividades.
- Associar exercícios a metas pessoais.

### Sequências e indicadores

- Acompanhar dias consecutivos atingindo metas.
- Consultar o histórico de atividades.
- Visualizar indicadores de progresso.

### Anotações e dificuldades

- Registrar tarefas e hábitos não realizados.
- Descrever os motivos das dificuldades.
- Consultar registros anteriores.

### Menu Insights

- Filtrar análises por **semana**, **mês** e **90 dias**.
- Acompanhar taxa de conclusão, total de atividades não realizadas e tarefas concluídas antecipadamente.
- Visualizar a frequência de todos os motivos de não realização e o ranking de atividades com maior dificuldade.
- Identificar padrões comportamentais e apresentar sugestões personalizadas baseadas inicialmente em regras determinísticas em Java, sem dependência de APIs externas.
- Preparar evolução futura para assistente conversacional com IA mediante proteção rigorosa dos dados pessoais ([SECURITY.md](../SECURITY.md)) e identidade visual definida no [Design System](DESIGN_SYSTEM.md).

### Assistente inteligente

- Analisar registros autorizados pelo usuário.
- Identificar possíveis padrões de comportamento.
- Sugerir melhorias na organização da rotina.
- Auxiliar na definição de estratégias para alcançar metas.

O assistente terá caráter orientativo e não substituirá profissionais de saúde ou outros especialistas.

### Notificações

- Lembretes de tarefas e hábitos.
- Avisos relacionados a metas.
- Notificações de progresso.

### Contas e privacidade

- Tela inicial local com opções de login, criação de conta por e-mail único e senha, e confirmação de propriedade do e-mail mediante código de verificação de uso único com validade e limites de tentativas/reenvio (`KR-018`).
- Login por e-mail para novas contas verificadas, preservando o acesso e os registros de contas anteriores provisionadas pelo terminal.
- Isolamento integral dos dados de cada conta autenticada.
- Proteção de informações pessoais e configuração de envio de e-mails por mecanismo privado fora do Git.
- Controle de acesso aos registros.

### Evoluções futuras planejadas (pós-estabilização local)

Com novas funcionalidades temporariamente suspensas durante a estabilização para uso diário local (`KR-018`), estão registradas para as próximas etapas do produto:

1. Acompanhamento e gerenciamento contínuos de tarefas e hábitos.
2. Heatmaps mensais e anuais de consistência.
3. Insights por categoria, recordes, dificuldades e correlações com humor e energia.
4. Diário rápido e revisão diária/semanal com ajustes de metas.

## 7. Diferencial pretendido

Integrar organização, acompanhamento de progresso e análise de dificuldades em uma única aplicação.

O KAIROS deverá ajudar o usuário a compreender não apenas o que realizou, mas também quais fatores podem estar dificultando sua evolução.

## 8. Princípios do produto

- Simplicidade.
- Facilidade de utilização.
- Personalização.
- Segurança e privacidade.
- Acessibilidade.
- Confiabilidade.
- Evolução contínua.
- Respeito à autonomia do usuário.

## 9. Evolução do produto

O projeto começou como TIKADO em Java console. Desde a KR-009.1, o foco é o MVP web para uso pessoal, com contas provisionadas localmente e dados persistentes e isolados por conta. A KR-009 (publicada na `main` em `17a4fbd`) entregou autenticação e gestão de tarefas; a KR-010 acrescentou hábitos recorrentes, rotina diária com consulta a datas anteriores e histórico individual integrados às tarefas na interface responsiva.

Gustavo Amaral conduz prioridades, requisitos e regras, toma decisões arquiteturais com apoio de IA e valida as entregas. Agentes implementam e testam as mudanças autorizadas.

Metas quantitativas, hidratação, exercícios, dashboard de indicadores, evolução de UX/UI, reforço de segurança, hospedagem, notificações e assistente inteligente seguem organizados no [roadmap](ROADMAP.md).

## 10. Limitações atuais

O KAIROS está direcionado à estabilização para uso diário exclusivamente local (`KR-018`), com persistência em PostgreSQL dedicado e inicialização pelo launcher local existente. O cadastro local exige confirmação do endereço de e-mail por código de 6 dígitos (requerendo configuração SMTP privada fora do Git para envio real), sem ativar contas não verificadas. Recuperação automática de senha, hospedagem externa (`KR-015` suspensa) e novas funcionalidades além da estabilização permanecem para etapas futuras. O protótipo de console em memória integra o histórico de aprendizado.

## 11. Decisões pendentes

- Definição do nome definitivo do produto (`KAIROS` adotado como nome provisório na `TK-008`).
- Identidade visual definitiva (tema escuro implantado na KR-013 e diretrizes cromáticas e estruturais do módulo Insights aprovadas em [DESIGN_SYSTEM.md](DESIGN_SYSTEM.md); solicitar o protótipo completo aprovado no ChatGPT antes da implementação visual de Insights).
- Regras de negócio detalhadas.
- Validação do MVP no uso pessoal e revisão das prioridades a partir desse uso.
- Modelo de inteligência artificial.
- Infraestrutura e hospedagem.
- Licenciamento definitivo para distribuição ou comercialização.
- Modelo de comercialização.

Inicialmente, o projeto mantém repositório público com todos os direitos autorais reservados e sem licença de código aberto (DT-011), podendo essa definição ser reavaliada conforme a evolução comercial do produto.

Essas decisões serão tomadas progressivamente, conforme a maturidade do projeto.

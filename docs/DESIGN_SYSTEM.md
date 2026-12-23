# KAIROS — Design System

A KR-013.1 usa HTML semântico, CSS e JavaScript nativos. Os estilos compartilhados ficam em `src/main/resources/static/app.css`. Os SVGs são locais e decorativos. O texto ou o nome acessível identifica cada ação.

## Paleta

| Papel | Variável | Cor |
|---|---|---|
| Fundo | --paper | #09090B |
| Superfície | --surface | #111114 |
| Card | --card | #18181B |
| Borda estrutural | --line | #27272A |
| Ação primária | --purple | #8B5CF6 |
| Texto de ação e foco | --accent | #A78BFA |
| Texto principal | --ink | #FAFAFA |
| Texto secundário | --muted | #A1A1AA |
| Sucesso | --success | #34D399 |
| Alerta | --paused-ink | #FBBF24 |
| Erro | --missed-ink | #FDA4AF |

## Composição

- Segoe UI com fallback do sistema. Título de página entre 1,75 e 2,25 rem, título de painel de 1,3 rem e corpo de 1 rem.
- Usar 8 a 12 px entre controles relacionados, 16 a 24 px entre blocos e largura de leitura máxima de 1120 px. Aplicar .panel a grupos funcionais e .empty a listas vazias.
- Reservar .primary com texto escuro para a ação principal. Usar .quiet para ações secundárias e .toggle para ações rápidas. Manter rótulos visíveis nos campos e foco com contorno de 3 px.
- Combinar barras de progresso com valores textuais. Manter mensagens em #notice com anúncio educado e erros de anotação no diálogo nativo. Respeitar prefers-reduced-motion.

## Navegação

Acima de 960 px, a barra lateral alterna entre 240 e 80 px. Em telas menores o menu abre no fluxo da página e fecha ao escolher um destino ou pressionar Escape dentro do cabeçalho. Manter aria-expanded no botão e aria-current no destino ativo.

Hoje usa uma régua de 24 horas com a linha roxa na posição do horário atual. A grade permite criar tarefas pelo teclado no início de cada hora e por toque ou clique em intervalos de 15 minutos. Blocos simultâneos ocupam colunas e abrem o diálogo de atividade. O formulário compartilhado de Tarefas atende cadastro, edição e reagendamento.

O painel reúne progresso, atividades sem horário, tarefas sem data, próximas atividades e hidratação. Em telas estreitas, aparece abaixo da linha do tempo. Metas, exercícios e atalhos de tarefas seguem em seção expansível. Minha rotina compartilha a data com Hoje, e os indicadores detalhados continuam disponíveis em Progresso.

## Módulo Insights

Diretrizes visuais aprovadas para o futuro menu **Insights**, mantendo o tema escuro e a implementação em HTML e CSS semânticos:

| Papel no módulo Insights | Cor | Uso previsto |
|---|---|---|
| Superfície de cartões e painéis | `#242329` | Contêineres de métricas, gráficos, ranking e sugestões |
| Destaque roxo | `#a78bfa` | Filtros ativos, ênfases visuais e barras principais (alinhado a `--accent`) |
| Indicador positivo | `#86efac` | Taxa de conclusão favorável, tarefas antecipadas e sinais de evolução |
| Indicador de atenção | `#fdba74` | Atividades não realizadas, concentração de motivos e pontos de dificuldade |

### Estrutura e componentes aprovados

- **Filtros segmentados de período:** alternância entre **Semana**, **Mês** e **90 dias**, com estado ativo anunciado por atributos acessíveis (`aria-pressed`).
- **Cartões de métricas em duas colunas:** exibição objetiva de taxa de conclusão, atividades não realizadas e tarefas concluídas antecipadamente, adaptando-se a uma coluna em larguras compactas sem rolagem horizontal da página (até `320 px`).
- **Gráficos de barras horizontais:** distribuição de frequência de todos os motivos de não realização, sempre acompanhada de rótulos e valores textuais legíveis.
- **Ranking de dificuldades e cartões de sugestões:** lista ordenada das atividades com maior recorrência de dificuldade e cartões de recomendações práticas geradas localmente.
- **Referência visual obrigatória:** preservar fielmente o layout aprovado por Gustavo no ChatGPT. **Solicitar o protótipo visual completo ao desenvolvedor antes de iniciar a implementação de interface do módulo Insights.**

## Módulo Minha Rotina (KR-019.1)

Referência visual aprovada diretamente por Gustavo para uso diário rápido, posicionando **Minha rotina** no topo do menu lateral (acima de **Visão geral**) e tornando-a a tela inicial após o login, enquanto o calendário permanece na **Visão geral**.

| Papel na Minha Rotina | Cor | Uso aprovado |
|---|---|---|
| Fundo principal e menu lateral | `#09090B` | Fundo preto uniforme sem gradientes ou sombras exageradas |
| Item ativo no menu lateral | `#36244F` / `#F1EAFF` / ícone `#B394FF` | Destaque roxo arredondado (`13 px`) do módulo ativo |
| Cartões superiores (Progresso e Hidratação) | `#201F26` (borda `#2B2A33`) | Dois cartões compactos em grafite (`14 px` de raio) alinhados em duas colunas |
| Barra de progresso do dia | `#9F7EF8` sobre trilho `#3D3C47` | Barra fina (`6 px`) exclusivamente roxa |
| Barra e ícone de hidratação | `#4DA3FF` / ícone `#3898FF` sobre `#3D3C47` | Ícone azul de duas gotas à esquerda do título e barra fina (`6 px`) azul |
| Botões rápidos de água (`+100 ml`, `+250 ml`) | `#2E2D37` (borda `#393844`) | Pílulas compactas abaixo da barra de hidratação |
| Botão primário (`+ Adicionar` / `Adicionar tarefa`) | `#784CE6` (hover `#8A60F2`, texto `#FFFFFF`) | Ação principal alinhada à direita do subtítulo `Atividades de hoje` |
| Painel da lista de atividades | `#141418` (borda `#202028`, divisórias `#23232C`) | Painel único com divisórias horizontais discretas, sem cartões individuais por item |
| Quadrado de conclusão (`✓`) | Apagado `#16261F` / `#4B8A68` · Ativo `#1E824C` / `#F0FDF4` | Destaca somente quando concluída (`DONE`); permite desmarcar voltando a pendente |
| Quadrado de não realização (`✕`) | Apagado `#2D1F24` / `#8F525D` · Ativo `#A82E3E` / `#FFF1F2` | Destaca somente quando não realizada (`MISSED`); permite desmarcar voltando a pendente |

### Diretrizes obrigatórias de composição da Minha Rotina

- **Cabeçalho limpo:** título `Minha rotina`, subtítulo com data por extenso (`Dia-da-semana, DD de mês`) à esquerda e navegação compacta (`<`, seletor de calendário e `>`) à direita.
- **Ausência de excessos:** apenas os dois cartões compactos no topo (**Progresso do dia** e **Hidratação**). Não adicionar gráficos, rankings, cartões extras, gradientes, sombras pesadas ou textos explicativos redundantes. Diferenciar ausência de atividades (`—` e `Sem atividades programadas`) de progresso parcial (`0%` a `99%`, `X de Y realizadas`).
- **Linha de atividade:** dois quadrados de estado à esquerda (`32–34 px`, raio `7 px`), nome da atividade (riscado e em tom atenuado `#A6A6B0` quando concluída) com categoria discreta opcional ao lado, horário abaixo do nome (`HH:MM`, `HH:MM – HH:MM` ou `Sem horário`) e botão de menu contextual de três pontos (`⋮`) alinhado à direita.
- **Estado vazio:** centralizado dentro do painel único com o texto `"Crie sua rotina"` e o botão `"Adicionar tarefa"`, abrindo o formulário de cadastro unificado.
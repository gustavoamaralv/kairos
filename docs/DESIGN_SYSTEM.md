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

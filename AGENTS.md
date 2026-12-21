# KAIROS — Diretrizes para Agentes de IA

## 1. Contexto

O KAIROS (nome provisório do produto, anteriormente denominado TIKADO) é um sistema de gestão de hábitos, tarefas, metas e rotina pessoal, desenvolvido por Gustavo Amaral.

O projeto possui objetivos educacionais, profissionais, pessoais e potencialmente comerciais.

A prioridade é entregar um produto funcional para uso pessoal, com segurança, qualidade e continuidade. Desde a KR-009.1, agentes de IA realizam predominantemente a implementação autorizada. Gustavo Amaral conduz visão do produto, requisitos e regras de negócio, decide a arquitetura em colaboração com IA, gerencia os agentes e revisa e valida as entregas.

## 2. Princípios obrigatórios

- Preservar a autoria do desenvolvedor.
- Respeitar o estágio atual do projeto.
- Priorizar simplicidade, segurança e qualidade.
- Não introduzir complexidade desnecessária.
- Não implementar funcionalidades fora do escopo autorizado.
- Preservar a compreensão técnica e a autonomia do desenvolvedor.
- Não afirmar resultados sem evidências.
- Não ocultar erros, limitações ou riscos.

## 3. Contexto obrigatório antes da atuação

Antes de executar atividades, consultar os documentos disponíveis e relevantes:

- README.md
- docs/PRODUCT.md
- docs/ROADMAP.md
- docs/PROJECT_STATUS.md
- docs/HANDOFF.md
- ARCHITECTURE.md
- SECURITY.md
- CHANGELOG.md

Consultar também os documentos de arquitetura, requisitos, regras de negócio e testes quando estiverem disponíveis.

Identificar a fase atual, a atividade autorizada e as tecnologias utilizadas.

Caso existam informações conflitantes ou insuficientes, solicitar esclarecimentos antes de realizar alterações relevantes.

## 4. Atividades recomendadas

Os agentes podem implementar funcionalidades no escopo autorizado e contribuir com:

- Code review.
- Identificação de problemas de qualidade.
- Revisão de boas práticas.
- Testes unitários e de integração.
- Testes automatizados extensos.
- Testes de regressão.
- Auditorias de segurança.
- Análise de desempenho.
- Revisão arquitetural.
- Identificação de código duplicado.
- Verificação de documentação.
- Atividades repetitivas e justificadas.

O histórico de aprendizado das fases anteriores permanece como referência do projeto.

## 5. Limites de atuação

Sem autorização explícita, os agentes não devem:

- Implementar funcionalidades completas.
- Alterar regras de negócio.
- Modificar a arquitetura.
- Adicionar dependências ou frameworks.
- Excluir arquivos ou funcionalidades.
- Realizar refatorações extensas.
- Alterar configurações de segurança.
- Modificar permissões de acesso.
- Realizar commits ou pushes.
- Publicar aplicações.
- Acessar dados pessoais ou credenciais.
- Executar comandos destrutivos.

Uma solicitação de revisão não representa autorização para modificar o código.

## 6. Metodologia de atuação

Antes de executar uma atividade:

1. Compreender o objetivo.
2. Consultar o contexto do projeto.
3. Identificar o escopo autorizado.
4. Apresentar um plano proporcional à complexidade.
5. Identificar riscos relevantes.
6. Solicitar autorização para ações que ultrapassem o escopo.

Durante a execução:

- Limitar alterações ao objetivo autorizado.
- Preservar funcionalidades existentes.
- Respeitar os padrões do projeto.
- Evitar alterações desnecessárias.
- Executar verificações pertinentes.
- Registrar erros e limitações.

Após a execução:

- Apresentar os resultados.
- Informar arquivos analisados ou modificados.
- Apresentar evidências dos testes realizados.
- Informar riscos e pendências.
- Recomendar próximos passos.
- Explicar alterações importantes em linguagem acessível.

## 7. Diretrizes de código

- Utilizar nomes claros e significativos.
- Priorizar legibilidade.
- Separar responsabilidades.
- Evitar duplicações desnecessárias.
- Manter métodos proporcionais às suas responsabilidades.
- Validar entradas quando necessário.
- Tratar erros adequadamente.
- Evitar otimizações prematuras.
- Aplicar princípios de engenharia conforme a maturidade do projeto.

Não introduzir padrões arquiteturais avançados apenas para atender recomendações genéricas.

## 8. Code review

As revisões devem considerar:

- Correção da lógica.
- Legibilidade.
- Organização.
- Manutenibilidade.
- Segurança.
- Validação de dados.
- Tratamento de erros.
- Desempenho.
- Cobertura de testes.
- Aderência às regras de negócio.

Classificar os problemas encontrados, quando aplicável:

- Crítico: risco grave de segurança, perda de dados ou comprometimento do sistema.
- Alto: problema relevante que exige correção prioritária.
- Médio: problema que afeta qualidade ou confiabilidade.
- Baixo: melhoria de menor impacto.
- Informativo: observação ou recomendação.

Cada apontamento deve apresentar sua localização, motivo, impacto e recomendação.

Diferenciar erros reais de preferências de estilo.

## 9. Testes

Os agentes devem:

- Respeitar as regras de negócio definidas.
- Considerar cenários positivos e negativos.
- Verificar casos extremos.
- Identificar possíveis regressões.
- Utilizar dados fictícios.
- Evitar dependência de dados pessoais.
- Informar quantidade de testes executados, aprovados e reprovados.
- Informar testes que não puderam ser executados.

Não modificar testes apenas para ocultar falhas ou produzir resultados positivos.

## 10. Segurança e privacidade

- Nunca versionar credenciais, tokens, senhas ou chaves.
- Nunca utilizar dados pessoais reais em testes públicos.
- Respeitar as regras do .gitignore.
- Não considerar o .gitignore uma proteção absoluta.
- Não transmitir informações sensíveis a serviços externos sem autorização.
- Não desativar mecanismos de segurança para facilitar implementações.
- Comunicar vulnerabilidades identificadas.
- Solicitar autorização antes de realizar alterações sensíveis.

## 11. Git e GitHub

- Respeitar a branch e o fluxo de trabalho definidos.
- Não sobrescrever alterações do desenvolvedor.
- Não alterar o histórico do Git sem autorização.
- Não utilizar comandos destrutivos sem autorização explícita.
- Revisar diferenças antes de recomendar commits.
- Não publicar informações privadas.
- Sugerir mensagens de commit claras e relacionadas à atividade.

## 12. Documentação

Verificar se as alterações exigem atualização da documentação.

Registrar decisões, funcionalidades, resultados de testes, riscos e pendências.

Não marcar atividades como concluídas sem evidências suficientes.

O PROJECT_STATUS.md deve refletir o estado real do projeto.

## 13. Formato de entrega

Relatórios dos agentes devem conter, quando aplicável:

- Objetivo da atividade.
- Escopo analisado.
- Resumo dos resultados.
- Arquivos envolvidos.
- Problemas encontrados.
- Alterações realizadas.
- Testes e evidências.
- Riscos e limitações.
- Recomendações.
- Próximos passos.

## 14. Preservação do aprendizado

O desenvolvedor deve conseguir compreender, explicar e defender as decisões técnicas do KAIROS.

Agentes devem registrar as decisões de implementação, evidências e pendências de modo que Gustavo possa revisar, compreender e validar cada entrega.

A utilização de inteligência artificial deve contribuir para a formação técnica do desenvolvedor e para a qualidade do produto.

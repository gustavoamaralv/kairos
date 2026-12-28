# KAIROS — Política de Segurança

## 1. Objetivo

Estabelecer diretrizes de segurança e privacidade para o desenvolvimento, manutenção e futura operação do KAIROS.

A segurança deve ser considerada durante todas as fases do projeto, desde sua configuração inicial até uma possível comercialização.

## 2. Estado atual

O MVP web local (`main`, esquema Flyway `V14`) oferece:

- **Autenticação e contas:** contas provisionadas pelo terminal, cadastro por e-mail único com confirmação por código de 6 dígitos (`V10`) e **recuperação de senha** por código de uso único no e-mail (`V14`), ambos com BCrypt custo 12, validade de 10 minutos, limite de 5 tentativas, cooldown de 60 segundos para reenvio e envio via SMTP TLS 1.2/1.3 nativo do JDK 21 (configuração privada fora do Git em `private/mail.properties` e DPAPI).
- **Sessão e cookies:** sessões de 30 minutos de inatividade, rotação do identificador no login e invalidação no logout. O cookie de sessão (`KAIROS_SESSION`) usa `HttpOnly` e `SameSite=Strict`, além de `Secure` no perfil `hosting`.
- **Banco e transporte:** dados persistentes em PostgreSQL 17.9 dedicado (`V1`–`V14`). O perfil padrão atende HTTP no loopback (`127.0.0.1:8080`), e o perfil `hosting` exige HTTPS.
- **Autorização e proteção:** o Spring Security valida CSRF em métodos de alteração. A API identifica a conta exclusivamente pela sessão e filtra todos os módulos (tarefas, hábitos, rotina, metas, hidratação, exercícios, treinos programados, diário, revisões semanais, progresso, insights e heatmap) pelo identificador do titular (`404` para registros de outra conta).
- **Limitação de requisições:** `LoginRateLimitFilter` aplica cotas por origem direta e nome de login em `/api/auth/login`, `/api/auth/register`, `/api/auth/verify-email`, `/api/auth/resend-verification`, `/api/auth/forgot-password` e `/api/auth/reset-password`, com armazenamento limitado em memória. O serviço ignora cabeçalhos de encaminhamento.

O uso autorizado nesta etapa é exclusivamente local. O perfil `hosting` (`KR-015` suspensa) foi validado em loopback com certificado fictício. Antes de eventual produção, validar infraestrutura, TLS, backups/recuperação, dependências e monitoramento. [Operação segura](docs/SECURITY_OPERATIONS.md) · [Inventário do JAR](docs/KR-014.2A-DEPENDENCIES.md)

## 3. Princípios de segurança

- Segurança desde o início do desenvolvimento.
- Privacidade por padrão.
- Princípio do menor privilégio.
- Validação de dados.
- Proteção de informações sensíveis.
- Separação de ambientes.
- Atualização de dependências.
- Revisão contínua de riscos.
- Coleta mínima de dados pessoais.

## 4. Segurança do repositório

O repositório principal do KAIROS será público.

É proibido versionar:

- Senhas.
- Tokens de autenticação.
- Chaves de API.
- Credenciais de banco de dados.
- Chaves privadas.
- Arquivos de configuração com informações sensíveis.
- Dados pessoais reais.
- Backups contendo informações privadas.

O arquivo .gitignore deverá ser mantido atualizado.

A exclusão de arquivos pelo .gitignore não substitui a revisão dos arquivos e alterações antes de commits e pushes.

Mantenha clusters locais, dumps SQL sem compactação, credenciais de conexão e dados de uso pessoal nos diretórios locais excluídos pelo Git. O repositório versiona as migrações SQL do Flyway junto com o código.

## 5. Separação de ambientes e dados

A estratégia prevista consiste em:

### Repositório público — kairos

- Código-fonte.
- Documentação.
- Testes.
- Configurações não sensíveis.
- Dados fictícios, quando necessários.

### Repositório privado — kairos-private

- Configurações não sensíveis específicas do ambiente pessoal.
- Documentação privada, quando necessária.

A criação do repositório privado ocorrerá quando houver necessidade real.

Dados pessoais e credenciais deverão permanecer em armazenamento privado apropriado, fora dos repositórios Git.

## 6. Segurança da aplicação

Durante a evolução do sistema, deverão ser implementados e avaliados:

- Validação de entradas.
- Tratamento seguro de erros.
- Autenticação de usuários.
- Autorização e controle de acesso.
- Armazenamento seguro de senhas.
- Isolamento dos dados de cada usuário.
- Proteção contra vulnerabilidades comuns.
- Comunicação criptografada.
- Gerenciamento seguro de credenciais.
- Registro seguro de eventos.
- Proteção contra acessos indevidos.

Esses mecanismos serão introduzidos conforme a arquitetura e a maturidade do projeto.

## 7. Privacidade e proteção de dados

O KAIROS deverá respeitar a privacidade dos usuários.

Diretrizes previstas:

- Coletar apenas informações necessárias.
- Informar a finalidade do tratamento de dados.
- Restringir o acesso a informações pessoais.
- Evitar exposição de dados em logs.
- Permitir a exclusão de dados conforme os requisitos aplicáveis.
- Definir políticas de retenção de informações.
- Avaliar requisitos da Lei Geral de Proteção de Dados (LGPD).

A conformidade legal deverá ser avaliada antes da disponibilização comercial do produto.

## 8. Inteligência artificial

A futura integração com modelos de inteligência artificial deverá considerar:

- Autorização do usuário para utilização de seus registros.
- Minimização dos dados enviados a serviços externos.
- Proteção de informações pessoais.
- Gerenciamento seguro de chaves de API.
- Avaliação das políticas de privacidade dos fornecedores.
- Validação das respostas geradas.
- Proteção contra instruções maliciosas.
- Transparência sobre limitações da inteligência artificial.

Nenhum dado pessoal deverá ser enviado indiscriminadamente a serviços externos.

## 9. Dependências e ferramentas

Antes de adicionar dependências:

- Avaliar sua necessidade.
- Verificar origem e confiabilidade.
- Avaliar vulnerabilidades conhecidas.
- Verificar compatibilidade com o projeto.
- Considerar condições de licenciamento.

As dependências deverão ser revisadas e atualizadas periodicamente.

## 10. Agentes de inteligência artificial

Os agentes utilizados no desenvolvimento deverão respeitar as diretrizes do AGENTS.md.

Seu acesso deverá ser limitado às atividades necessárias.

Agentes não deverão acessar credenciais ou dados pessoais sem autorização específica, nem publicar informações privadas.

Resultados de auditorias e revisões deverão ser verificados antes da incorporação de alterações.

## 11. Testes e auditorias

Conforme a evolução do projeto, serão realizados:

- Testes de validação de entradas.
- Testes de autenticação e autorização.
- Testes de isolamento de dados.
- Revisões de código.
- Análises de dependências.
- Auditorias de segurança.
- Testes de regressão relacionados à segurança.

Utilizar dados fictícios durante os testes.

## 12. Comunicação de vulnerabilidades

Vulnerabilidades não devem ser divulgadas publicamente antes de sua análise e tratamento.

Não publicar credenciais, dados pessoais ou detalhes sensíveis em issues públicas.

Um canal privado para comunicação responsável de vulnerabilidades será definido antes da disponibilização pública da aplicação.

## 13. Resposta a incidentes

Caso uma credencial ou informação sensível seja exposta:

1. Interromper novas exposições.
2. Revogar ou substituir credenciais comprometidas.
3. Avaliar o alcance do incidente.
4. Remover informações expostas quando possível.
5. Corrigir a causa do problema.
6. Registrar o incidente de forma segura.
7. Adotar medidas preventivas.

Excluir um arquivo em um novo commit não garante sua remoção do histórico do Git.

## 14. Manutenção desta política

Este documento deverá ser atualizado conforme novas tecnologias, funcionalidades, integrações e riscos forem incorporados ao KAIROS.

As diretrizes aqui descritas representam compromissos de desenvolvimento e não uma certificação de segurança ou conformidade legal.

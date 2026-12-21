# Arquitetura do KAIROS

O MVP é um monólito modular em Java 21. Um processo Spring Boot serve a API e a interface na mesma origem e persiste dados em um PostgreSQL dedicado.

| Pacote ou diretório | Responsabilidade |
|---|---|
| `br.com.kairos.account` | Conta persistente, provisionamento local e identidade para o Spring Security |
| `br.com.kairos.security` | Autenticação, sessão, CSRF, cabeçalhos e limitação de login |
| `br.com.kairos.task` | Validação, transações, autorização por titular e CRUD de tarefas |
| `br.com.kairos.web` | Respostas de erro comuns à API |
| `src/main/resources/static` | Interface em HTML, CSS e JavaScript |
| `src/main/resources/db/migration` | Evolução versionada do esquema via Flyway |
| `src/br` | Protótipo de console preservado fora do build Maven |

## Identidade e persistência

O perfil `provision` abre o banco e recebe credenciais pelo terminal interativo antes de encerrar. A aplicação web usa o identificador da conta autenticada para consultar tarefas. A chave estrangeira `task.owner_id` vincula o registro à conta, e o índice por conta e ID atende a listagem. Alterações são transacionais. A versão gerenciada pelo JPA detecta atualizações concorrentes no banco e permite devolver HTTP 409.

O Flyway controla o histórico do esquema e o Hibernate valida os mapeamentos. O navegador solicita um token CSRF antes da primeira escrita e o renova após mudanças de autenticação. Os valores retornados da API entram no DOM como texto.

## API

| Método e rota | Resultado |
|---|---|
| `GET /api/auth/csrf` | Nome do cabeçalho e token CSRF |
| `POST /api/auth/login` | Login por formulário codificado, HTTP 204 |
| `GET /api/auth/session` | Usuário autenticado |
| `POST /api/auth/logout` | Encerramento da sessão, HTTP 204 |
| `GET /api/tasks` | Tarefas da conta, das mais novas para as mais antigas |
| `POST /api/tasks` | Cria tarefa pendente, HTTP 201 |
| `GET /api/tasks/{id}` | Consulta tarefa da conta |
| `PUT /api/tasks/{id}` | Atualiza nome, anotações, horário e duração |
| `PATCH /api/tasks/{id}/completion` | Define `completed` como `true` ou `false` |
| `DELETE /api/tasks/{id}` | Exclui a tarefa, HTTP 204 |

Tarefas inexistentes ou de outra conta retornam 404. Autenticação ausente retorna 401 na consulta protegida. Uma escrita com token CSRF ausente ou inválido retorna 403. O limite de login retorna 429 e `Retry-After`.

## Referência técnica

| Origem versionada no FinanceControl Web | Uso no KAIROS |
|---|---|
| [SecurityConfig.java](https://github.com/gustavoamaralv/financecontrol-web/blob/main/src/main/java/br/com/financecontrol/security/SecurityConfig.java) · blob `9121ca2` | Adaptação do fluxo de autenticação JPA, BCrypt fator 12, formulário HTTP, login e logout HTTP 204 e cabeçalhos. O KAIROS usa o repositório padrão de CSRF em sessão. |
| [AuthRateLimiter.java](https://github.com/gustavoamaralv/financecontrol-web/blob/main/src/main/java/br/com/financecontrol/security/AuthRateLimiter.java) e [AuthRateLimitFilter.java](https://github.com/gustavoamaralv/financecontrol-web/blob/main/src/main/java/br/com/financecontrol/security/AuthRateLimitFilter.java) · blobs `70c5b2f` e `141cefb` | Adaptação da janela com expiração, memória limitada e filtro antes da autenticação. Reserva atômica por endereço da conexão direta. |
| [Usuario.java](https://github.com/gustavoamaralv/financecontrol-web/blob/main/src/main/java/br/com/financecontrol/model/Usuario.java), [UsuarioRepository.java](https://github.com/gustavoamaralv/financecontrol-web/blob/main/src/main/java/br/com/financecontrol/repository/UsuarioRepository.java) e [pom.xml](https://github.com/gustavoamaralv/financecontrol-web/blob/main/pom.xml) · blobs `f175ecd`, `e085e30` e `c46238b` | Referência para conta JPA, busca por identificador e combinação PostgreSQL/Flyway. Esquema próprio do KAIROS. |
| [index.html](https://github.com/gustavoamaralv/financecontrol-web/blob/main/src/main/resources/static/index.html) e [app.js](https://github.com/gustavoamaralv/financecontrol-web/blob/main/src/main/resources/static/app.js) · blobs `babbbcd` e `8c86119` | Referência para frontend estático, formulário, cliente HTTP e renovação do CSRF. Interface KAIROS original. |

A leitura do FinanceControl foi limitada aos arquivos versionados acessíveis pelo conector GitHub. As migrações SQL, os testes de segurança e o tratador de erros da referência ficaram sem confirmação. O KAIROS implementa esses artefatos com código próprio.

O FinanceControl referencia Java 25. O KAIROS usa Spring Boot 4.2.1 com `--release 21`. Os scripts Maven Wrapper vêm da distribuição Apache 3.3.4, com Maven 3.10.3 e checksum fixado. [Requisitos do Spring Boot](https://docs.spring.io/spring-boot/system-requirements.html) · [Apache Maven Wrapper](https://maven.apache.org/tools/wrapper/)

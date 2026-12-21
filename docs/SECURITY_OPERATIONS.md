# Operação segura do KAIROS

## Transporte no ambiente local e na futura hospedagem

O perfil padrão atende HTTP em `127.0.0.1:8080`. Antes de encaminhar uma solicitação HTTP, o filtro exige que a origem e a interface do conector sejam loopback. Use esse perfil em uma estação de trabalho, sem proxy, túnel ou redirecionamento de portas para outras máquinas.

Para preparar uma instância externa, use o perfil `hosting` (`--spring.profiles.active=hosting`). O conector padrão escuta em `127.0.0.1:8443`, com TLS 1.2 e 1.3. Configure `KAIROS_TLS_KEY_STORE` com a localização de um PKCS#12 montado fora do JAR e `KAIROS_TLS_KEY_STORE_PASSWORD` via gerenciador de segredos. A aplicação rejeita pedidos sem HTTPS no perfil e emite `KAIROS_SESSION` com `Secure`, `HttpOnly` e `SameSite=Strict`. O Spring Security emite HSTS em HTTPS. As sessões expiram após 30 minutos de inatividade.

Na infraestrutura:

- Publique somente HTTPS ou redirecione HTTP para HTTPS na borda antes de receber credenciais. Configure o nome público, a cadeia de confiança e a renovação de certificados. Restrinja a porta do backend à borda. Se a borda abrir uma segunda conexão, use HTTPS com validação do certificado do backend. Preserve a mesma origem pública da interface e API.
- O serviço ignora `Forwarded` e `X-Forwarded-*`. Na borda, descarte os cabeçalhos encaminhados recebidos de clientes. Mantenha a estratégia de cabeçalhos desativada no backend.
- Use PostgreSQL privado, com credenciais separadas do endereço JDBC. Quando o banco estiver em outro host, verifique o certificado e o nome do servidor com `sslmode=verify-full`. Restrinja a rede e as permissões da conta de aplicação. [Configuração de TLS do pgJDBC](https://jdbc.postgresql.org/documentation/ssl/)
- Valide na topologia escolhida HTTPS, bloqueio do backend direto, cookies, HSTS, CSRF, login, logout, redirecionamento de HTTP, limites e renovação de certificados antes de disponibilizar acesso externo. A validação da KR-014.2A executou em loopback com certificado fictício.

## Limitação de login

Cada processo admite até 30 requisições em cinco minutos por endereço da conexão, oito em cinco minutos pelo par endereço e nome de login e 12 em um minuto por nome de login somando todas as origens. As cotas contam pedidos admitidos após o CSRF, independentemente da existência da conta ou do resultado da autenticação. Um pedido recusado não reinicia as janelas. A resposta HTTP 429 inclui `Retry-After` em segundos. Há limite de quatro tentativas simultâneas e limites fixos para o número de chaves retidas em memória.

Assumir a mesma cota para nomes existentes e inexistentes evita que o limitador indique se uma conta existe. A cota distribuída ainda permite atrasar temporariamente o login legítimo de um nome sob ataque. Uma rede compartilhada pode atingir a cota por origem. Esgotamento das tabelas limita chaves novas até liberar espaço. Os contadores são locais ao processo e reiniciam com ele. A borda deve complementar com limites por origem confiável, proteção contra volume e métricas agregadas. Atrás de proxy, a cota por origem do backend se aplica à conexão do proxy e agrega seus clientes. Valide esse comportamento com o tráfego esperado. Antes de usar réplicas, defina como compartilhar a limitação distribuída e coordenar sessões e revogações.

## Troca administrativa de senha e revogação de sessões

1. Confirme a identidade da pessoa pelo canal administrativo e a conta que será alterada. Anuncie a janela de manutenção quando possível. Retire a instância da borda e pare todos os processos web do KAIROS para invalidar suas sessões em memória. A operação encerra as sessões de todas as contas. Se for preciso apenas revogar as sessões, reinicie os processos com a mesma configuração.
2. Em terminal privado e interativo, configure a conexão para o banco esperado com o mecanismo de segredos habitual e execute o mesmo JAR do ambiente em modo administrativo. Confira a identidade do ambiente antes de confirmar. O modo administrativo não inicia o servidor web.

   ```powershell
   java -jar target/kairos-0.1.0-SNAPSHOT.jar --spring.profiles.active=provision --rotate-password
   ```

3. Informe o nome da conta e digite duas vezes uma senha nova, exclusiva, com pelo menos 15 caracteres e até 72 bytes UTF-8. O terminal não exibe a senha. Não inclua a senha em argumentos, histórico, logs ou mensagens. Confirme que a operação exibiu `Senha substituída.` e encerrou com sucesso.
4. Reinicie os processos web mantendo sessões em memória sem persistência ou restauração. Verifique com conta fictícia no ambiente de teste que um cookie anterior retorna 401, que a senha anterior falha e que a nova permite entrar. Se a implantação passar a usar sessões persistentes ou compartilhadas, ajuste o procedimento para apagar as sessões no armazenamento antes de reabrir o serviço.

## Dados pessoais e logs

- Trate nomes de login, tarefas, hábitos, metas, hidratação, exercícios e anotações como dados privados. Restrinja o acesso por conta e conceda acesso administrativo apenas a operadores autorizados. Use contas e registros fictícios em testes e diagnósticos compartilhados.
- Mantenha a captura de detalhes das requisições, parâmetros SQL e logs de acesso do Tomcat desativada na configuração padrão. Na borda, banco e monitoramento, evite gravar corpos, query strings, cookies, cabeçalhos de autenticação, tokens CSRF, senhas ou hashes. Erros de driver e do banco podem conter dados das consultas ou das linhas. Revise a configuração de logs dos serviços e, para PostgreSQL, use `logServerErrorDetail=false` na configuração do pgJDBC se esses detalhes não forem necessários.
- Para detectar abuso, prefira contadores agregados de 401 e 429, latência e disponibilidade. Restrinja a leitura de logs e defina retenção e expiração. URLs JDBC e mensagens de inicialização podem registrar endereço e nome do banco, portanto mantenha os segredos da conexão separados da URL.

## Backup e recuperação

Defina frequência, retenção, responsáveis, perda máxima de dados (RPO) e tempo de recuperação (RTO) antes de hospedar. Use snapshots consistentes do provedor ou `pg_dump` com arquivo customizado, conforme o RPO. Registre também como recuperar papéis, permissões e a configuração do serviço. Se precisar recuperar até um instante específico, planeje backup físico e arquivamento WAL. [Backups no PostgreSQL](https://www.postgresql.org/docs/17/backup.html)

Mantenha backups criptografados e com acesso restrito em local separado do serviço. Separe o acesso às chaves e registre verificações de integridade e expiração. Ensaie a restauração em banco vazio e isolado, com versão compatível do PostgreSQL. Verifique o histórico Flyway, os vínculos de dados e os fluxos básicos com dados fictícios. Em recuperação real, trate cópias restauradas com os mesmos controles do banco de origem e avalie a troca de senhas se o backup restaurar hashes anteriores. Registre o tempo medido e a última recuperação bem-sucedida. A infraestrutura, a estratégia de backups e o ensaio de recuperação para futura hospedagem permanecem pendentes.

### Validação privada da V6

Na máquina de desenvolvimento, o operador pode usar `& .\target\kr0143-etapa-privada.ps1` no PowerShell, a partir da raiz do projeto e na mesma conta Windows do launcher. O roteiro local identifica o JAR e a referência DPAPI no inicializador e valida a pasta padrão de backup. Com a aplicação ativa, só encerra o processo após conferir a porta, o JAR e a conexão com o PostgreSQL dedicado. Se o destino de backup falhar na verificação de caminho e ACL, solicita outra pasta privada. Se a identidade do processo ou a configuração do launcher for ambígua, interrompe antes da alteração.

1. Pare a aplicação pessoal e confirme seu encerramento. Para backup físico, encerre o PostgreSQL de forma limpa e confirme que o cluster saiu. Arquive o cluster completo, incluindo WAL e eventuais tablespaces, em armazenamento privado. Registre o SHA-256 do arquivo. [Backup físico no PostgreSQL](https://www.postgresql.org/docs/17/backup-file.html)
2. Restaure em diretório exclusivo, compare a integridade da cópia com a origem e inicie o PostgreSQL restaurado em loopback, em outra porta. Confirme que o cliente aponta para a cópia antes de qualquer consulta ou migração. Execute a consulta abaixo com o operador autorizado. Ela devolve apenas um booleano.

   ```sql
   SELECT NOT EXISTS (
       SELECT 1 FROM goal_entry
       WHERE NOT ((source = 'MANUAL' AND exercise_id IS NULL)
               OR (source = 'EXERCISE' AND exercise_id IS NOT NULL))
   ) AND to_regclass('goal_target_goal_date_idx') IS NOT NULL
     AND to_regclass('hydration_goal_owner_date_idx') IS NOT NULL AS v6_compatível;
   ```

3. Com resultado verdadeiro e Flyway em V5, aponte o JAR candidato para a cópia com a configuração privada habitual. Confirme que somente a V6 foi aplicada e que a aplicação iniciou. Verifique HTTP 200 na página inicial e 401 em uma rota privada sem sessão. Encerre a cópia e reconfira a integridade do backup antes de prosseguir.
4. Atualize o ambiente pessoal com o mesmo JAR e confirme a V6, a inicialização e as mesmas respostas HTTP. Preserve o backup e o JAR anterior para recuperação. Se houver incompatibilidade, falha ou dúvida sobre a origem da conexão, interrompa a atualização e a publicação. Compartilhe somente os resultados das verificações.

# Continuidade do KAIROS

## KR-009.1 — MVP web

- Início em 21/12/2026. Gustavo confirmou a exclusividade de escrita no projeto. A branch de trabalho é `feat/kr009-web-mvp`, criada a partir de `d83de75`.
- O checkpoint `2df61aa` preserva a renomeação de TIKADO para KAIROS, o protótipo de console e as alterações documentais que já estavam no workspace.
- Referência técnica consultada pelo conector GitHub em leitura. A implementação web começa em `src/main`. O protótipo permanece em `src/br`.

### Checkpoint de implementação

- Monólito modular com conta provisionada pelo terminal, sessão, CSRF, limitação de login, dados isolados por conta, API REST e interface web.
- Spring Boot 4.2.1 com compilação Java 21. Maven Wrapper Apache 3.3.4, distribuição 3.10.3 com checksum fixado.
- Proveniência do reaproveitamento em [ARCHITECTURE.md](../ARCHITECTURE.md). As migrações, o tratamento de erros e os testes do KAIROS têm implementação própria. A leitura desses artefatos no FinanceControl ficou sem confirmação.

### Evidências e continuidade

- Maven `test` com H2 e `verify` com PostgreSQL 17.9 portátil. Em cada rodada, 7 testes passaram, com 0 falhas, 0 erros e 0 ignorados. Flyway aplicou a V1, e o Maven produziu `target/kairos-0.1.0-SNAPSHOT.jar`.
- O JAR provisionou uma conta fictícia em terminal interativo. O Chrome headless validou login, cadastro de tarefa, edição, conclusão, reabertura, exclusão e logout. Login e painel ficaram sem rolagem horizontal em 320, 390, 768 e 1440 px. Um novo processo do JAR recuperou a conta e a tarefa após o reinício. A verificação HTTP confirmou 429 com `Retry-After` após dez requisições de login na mesma janela.
- A árvore Maven listou 85 dependências de runtime e compilação. A consulta a essas versões na OSV retornou zero alertas. O Flyway emitiu aviso sobre a versão H2 da suíte. O PostgreSQL portátil 18.3 falhou no bootstrap no Windows, e o 17.9 foi usado para verificação.
- Implementação e validação técnica local entregues para revisão de Gustavo. Uso pessoal a validar com banco dedicado. Operação em produção, TLS e recuperação de dados ficam pendentes. O alvo de 31/12/2026 permanece condicionado à aceitação.
- O único commit local autorizado ficou reservado ao checkpoint do protótipo. O diff web segue no workspace da branch `feat/kr009-web-mvp` para revisão.

## Validação funcional local

- Início na mesma branch e com o diff do MVP preservado. A preparação usa o JAR já verificado e o PostgreSQL 17.9 portátil que estava disponível no workspace. Os dados da validação terão um cluster próprio em `data/kairos-local`, fora do índice Git.
- Preparação concluída em 21/12/2026. Cluster exclusivo com checksums, autenticação SCRAM e papéis separados para administração e aplicação. O banco `kairos_local` escuta em `127.0.0.1:54329`. A ACL do diretório restringe o acesso à conta Windows responsável e ao sistema. Os segredos gerados para o banco ficam protegidos via DPAPI.
- Aplicação em `http://127.0.0.1:8080`. Flyway aplicou a V1, página inicial e endpoint de CSRF retornaram HTTP 200 e a API sem sessão retornou 401. Ambos os processos foram verificados em loopback.
- Gustavo pode executar `.\data\kairos-local\kairos.cmd provision` em um PowerShell interativo na raiz do projeto e digitar a senha da conta sem eco. A conta pessoal e a validação do fluxo autenticado neste banco estão pendentes. Após encerrar os processos ou reiniciar o computador, execute `.\data\kairos-local\kairos.cmd` pela mesma conta Windows para iniciar o ambiente.

## Consolidação da KR-009

- Gustavo informou a aceitação funcional inicial do MVP. A consolidação começou na branch `feat/kr009-web-mvp`, a partir do checkpoint `2df61aa`, com o índice limpo e o trabalho anterior preservado.
- A revisão declarou POST no formulário de login, alinhou os limites de entrada no login e no provisionamento e rejeitou duração fracionária e caractere NUL em tarefas. O `.gitignore` passou a cobrir arquivos locais adicionais de credenciais e backups.
- Em cópia isolada do candidato, Maven offline `verify` com H2 e `test` com PostgreSQL 17.9 descartável tiveram 7 aprovações cada, sem falhas, erros ou testes ignorados. Flyway aplicou a V1 nos dois bancos. O JAR da revisão foi empacotado na cópia isolada e o PostgreSQL de teste foi encerrado.
- A aceitação inicial encerra a validação funcional desta etapa. HTTPS, monitoramento e verificação de backup e restauração permanecem pendentes para operação fora do ambiente local.

# Gestão administrativa de locais Tasks

## Execution Protocol (MANDATORY -- do not skip)

Implement these tasks with the `tlc-spec-driven` skill: **activate it by name and follow its Execute flow and Critical Rules.** Do not search for skill files by filesystem path. The skill is the source of truth for the full flow (per-task cycle, sub-agent delegation, adequacy review, Verifier, discrimination sensor).

**If the skill cannot be activated, STOP and tell the user - do not proceed without it.**

Sem commits do agente (AD-001): cada task termina com o gate verde e as mudanças ficam no working tree.

---

**Design**: `.specs/features/gestao-de-locais/design.md`
**Status**: In Progress
**Approved**: 2026-11-29 - user: "Pode começar. Vamos seguir uma regra que a cada final de task, manda um resumo do que foi feito, do que foi implementado e a questão dos testes também."
**Build**: `./mvnw -q verify`

**Desvios do processo da skill, escolhidos pelo usuário em 2026-11-29:**

- Sem commits (AD-001 mantida). Cada task termina com o gate verde no working tree; as checagens que exigem árvore limpa no `HEAD` não se aplicam.
- Sem Python na máquina. Os scripts `validate_*.py` e `check_proofs.py` não rodam; as mesmas checagens são feitas lendo os arquivos, e as provas rodam à mão no fim.
- Execução inline nesta sessão, sem sub-agentes por lote. O Verificador independente roda no fim.

---

## Test Coverage Matrix

| Code layer | Test type | Coverage expectation |
| ---------- | --------- | -------------------- |
| Migrações / schema | integration (PostGIS em Testcontainers, consultas ao catálogo) | Cada tabela, coluna, restrição e RLS do design |
| Segurança | integration (MockMvc + banco real) | 401, 403 e 200 em cada rota de `/admin/**` |
| Serviço de gestão | integration via rotas (MockMvc + banco real) | ACs 1:1, cada campo inválido |
| Descoberta | integration | Desativado e evento encerrado fora; evento futuro dentro |
| Fronteiras | `ModularidadeTests` | `administracao` e `locais` independentes |

## Gate Check Commands

| Gate Level | When to Use | Command |
| ---------- | ----------- | ------- |
| quick | Uma classe de teste | `./mvnw -q test -Dtest=<Classe>` |
| full | Integração | `./mvnw test` |
| build | Fim de fase | `./mvnw verify` |

---

## Execution Plan

### Phase 0: Pré-requisito

```
T0
```

### Phase 1: Administrador

```
T1 → T2
```

### Phase 2: Locais

```
T3 → T4 → T5 → T6 → T7 → T8
```

### Phase 3: Fechamento

```
T9 → T10
```

---

## Task Breakdown

### T0: Corrigir a integração com o R2

**What**: Declarar `software.amazon.awssdk:s3` no `pom.xml`; trocar os `@Value` por `R2Propriedades`; usar um só endpoint no `S3Client` e no `S3Presigner`; ligar `R2Config` e `R2Service` só quando configurados, com um `ArmazenamentoService` padrão que devolve a chave; documentar as variáveis no `.env.example`.
**Where**: `src/main/java/br/com/mapae/compartilhado/integracoes/cloudflare/`, `pom.xml`, `.env.example`
**Depends on**: None
**Requirement**: GLOC-39, GLOC-40, GLOC-41

**Done when**:

- [x] `./mvnw test` roda sem nenhuma variável `CLOUDFLARE_*`
- [x] Teste da URL pública com e sem o R2 configurado
- [x] Gate check passes: `./mvnw test` (162 testes, 0 falhas, 2026-11-29)

**Tests**: integration
**Gate**: full

---

### T1: Módulo `administracao` e login do admin

**What**: `TipoPerfil.ADMIN`; migração `V<timestamp>__criar_administrador.sql`; `Administrador`, `AdministradorRepository`, `ContasDeAdministrador` (login, `ProvedorDeConta`, criação na subida por `MAPAE_ADMIN_EMAIL` e `MAPAE_ADMIN_SENHA`); `AdminsController`; variáveis no `.env.example`.
**Where**: `src/main/java/br/com/mapae/administracao/`
**Depends on**: T0
**Reuses**: `DadosDeAcesso`, `Autenticador`, `ContasDeUsuario` como modelo
**Requirement**: GLOC-01 a GLOC-06

**Done when**:

- [x] Teste de schema da tabela `administrador` (colunas, índices, CHECK, RLS)
- [x] Admin criado na subida; a segunda subida não duplica; sem variáveis, nada é criado
- [x] Login 200 com `perfil = ADMIN`; 401 igual para login e senha errados; 403 para conta não ATIVO
- [x] `/contas/eu`, primeiro acesso e troca de senha funcionam para o admin
- [x] `ModularidadeTests` verde
- [x] Gate check passes: `./mvnw test` (185 testes, 0 falhas, 2026-11-29)

**Tests**: integration
**Gate**: full

---

### T2: Restringir `/api/v1/admin/**` a ADMIN

**What**: `JwtAuthenticationConverter` da claim `perfil`, regra `hasAuthority("PERFIL_ADMIN")` e `AccessDeniedHandler` em Problem Details.
**Where**: `src/main/java/br/com/mapae/compartilhado/seguranca/SegurancaConfig.java` (modify)
**Depends on**: T1
**Requirement**: GLOC-07, GLOC-08, GLOC-09

**Done when**:

- [x] Sem token 401; USUARIO 403; LOJA 403; ADMIN passa (rota de teste ou a primeira rota real)
- [x] As rotas públicas e `/contas/**` continuam como antes (`SegurancaTests`, `CorsTests` verdes)
- [x] Gate check passes: `./mvnw test` (193 testes, 0 falhas, 2026-11-29)

**Tests**: integration
**Gate**: full

---

### T3: Migração e mapeamento JPA dos locais

**What**: Migração `V<timestamp>__gestao_de_locais.sql` com `categoria` (11 categorias), colunas novas em `local`, `local_horario`, `local_foto`, índice de `situacao` e RLS. Entidades `Categoria`, `HorarioFuncionamento`, `FotoLocal`, o embeddable `Endereco`, os enums `SituacaoLocal`, `FaixaPreco` e `DiaSemana`, e os campos novos em `Local`.
**Where**: `src/main/resources/db/migration/`, `src/main/java/br/com/mapae/locais/dominio/`
**Depends on**: T2
**Requirement**: GLOC-10, GLOC-38

**Done when**:

- [x] Sobe com `ddl-auto=validate`
- [x] Teste de schema: colunas, CHECKs, FKs, unicidade das fotos, RLS e as 11 categorias
- [x] As linhas que já existiam (local do V2 e loja) continuam iguais e com `situacao = ATIVO`
- [x] Gate check passes: `./mvnw test` (217 testes, 0 falhas, 2026-11-29)

**Tests**: integration
**Gate**: full

---

### T4: `GET /api/v1/categorias`

**What**: `CategoriasController` público.
**Where**: `src/main/java/br/com/mapae/locais/web/CategoriasController.java`
**Depends on**: T3
**Requirement**: GLOC-11

**Done when**:

- [x] Devolve as 11 categorias por `nome`, sem token
- [x] Gate check passes: `./mvnw -q test -Dtest=CategoriasTests` (5 testes; suíte completa 222, 0 falhas, 2026-11-29)

**Tests**: integration
**Gate**: quick

---

### T5: Cadastro e consulta pelo admin

**What**: `LocalRequest`, `LocalAdminResponse`, `GestaoDeLocais.cadastrar/buscar/listar`, `AdminLocaisController` (POST, GET lista, GET id), `LocalInvalidoException` e `LocalNaoEncontradoException`.
**Where**: `src/main/java/br/com/mapae/locais/aplicacao/GestaoDeLocais.java`, `src/main/java/br/com/mapae/locais/web/AdminLocaisController.java`
**Depends on**: T4
**Requirement**: GLOC-12 a GLOC-24

**Done when**:

- [x] Cadastro válido 201 com `Location`, `situacao = ATIVO` e `criadoPor` = id do admin
- [x] Um teste por campo obrigatório faltando ou fora da regra (400 com o campo)
- [x] Categoria inexistente, horário sobreposto (inclusive o que passa da meia-noite), mais de 10 fotos, foto repetida, evento sem período, `fim <= inicio`, evento com horários e não evento com período: todos dão 400
- [x] Nome repetido aceito; campos do servidor no corpo são ignorados
- [x] Lista: paginação padrão, limites (400), filtros de situação, categoria e nome; mostra os desativados
- [x] Detalhe 200 e 404
- [x] Gate check passes: `./mvnw test` (325 testes, 0 falhas, 2026-11-29)

**Tests**: integration
**Gate**: full

---

### T6: Edição

**What**: `PUT /api/v1/admin/locais/{id}` e `GestaoDeLocais.editar`.
**Where**: `src/main/java/br/com/mapae/locais/aplicacao/GestaoDeLocais.java` (modify)
**Depends on**: T5
**Requirement**: GLOC-25 a GLOC-29

**Done when**:

- [x] Edição válida 200, com `atualizadoPor` e `atualizadoEm` gravados
- [x] Corpo inválido 400 sem alterar nada no banco
- [x] 404; local desativado editável e continua desativado
- [x] Editar uma loja não mexe no login dela (o login da loja continua funcionando)
- [x] Gate check passes: `./mvnw test` (342 testes, 0 falhas, 2026-11-29)

**Tests**: integration
**Gate**: full

---

### T7: Desativação e reativação

**What**: `POST` e `DELETE /api/v1/admin/locais/{id}/desativacao`.
**Where**: `src/main/java/br/com/mapae/locais/web/AdminLocaisController.java` (modify)
**Depends on**: T6
**Requirement**: GLOC-30 a GLOC-34

**Done when**:

- [x] 204 nas duas operações; repetir não altera nada (datas iguais)
- [x] `desativadoPor` e `desativadoEm` gravados e limpos na reativação
- [x] A linha, os horários e as fotos continuam no banco
- [x] Loja desativada continua logando
- [x] 404
- [x] Gate check passes: `./mvnw test` (352 testes, 0 falhas, 2026-11-29)

**Tests**: integration
**Gate**: full

---

### T8: Descoberta e `DisponibilidadeDeLocal`

**What**: Filtro `situacao = 'ATIVO' AND (fim IS NULL OR fim > now())` nas 4 queries do `LocalRepository`; a interface `DisponibilidadeDeLocal` como `@NamedInterface`.
**Where**: `src/main/java/br/com/mapae/locais/dominio/LocalRepository.java` (modify), `src/main/java/br/com/mapae/locais/aplicacao/DisponibilidadeDeLocal.java`
**Depends on**: T7
**Requirement**: GLOC-35, GLOC-36, GLOC-37

**Done when**:

- [x] Desativado e evento encerrado fora de `/area` e de `/proximos` (com e sem raio, com e sem coordenadas)
- [x] Evento futuro e reativado aparecem
- [x] `aceitaInteracao`: falso para inexistente, desativado e evento encerrado; verdadeiro para ativo
- [x] `ConsultasGeograficasTests` continua verde
- [x] Gate check passes: `./mvnw verify` (367 testes, 0 falhas, jar gerado, 2026-11-29)

**Tests**: integration
**Gate**: build

---

### T9: Documentação

**What**: Revisar as anotações do Swagger das rotas novas; atualizar a situação das ADs 040 a 051 em `docs/decisões.md` e o handoff no `.specs/STATE.md`.
**Where**: `docs/decisões.md`, `.specs/STATE.md`
**Depends on**: T8
**Requirement**: —

**Done when**:

- [x] `DocumentacaoApiTests` verde, com as rotas de `/admin/**` usando o esquema Bearer
- [x] Gate check passes: `./mvnw verify` (368 testes, 0 falhas, 2026-11-29)

**Tests**: integration
**Gate**: build

---

### T10: Aplicar as migrações no Supabase

**What**: Subir a aplicação com o `.env` para o Flyway aplicar as migrações novas e conferir o catálogo.
**Where**: `.env` (somente leitura)
**Depends on**: T9
**Requirement**: GLOC-01, GLOC-10, GLOC-38

**Done when**:

- [ ] O log do Flyway mostra as versões novas aplicadas
- [ ] `administrador`, `categoria`, `local_horario` e `local_foto` existem com RLS; as linhas antigas de `local` estão ATIVO
- [ ] Cada integrante sabe que precisa de `MAPAE_ADMIN_EMAIL` e `MAPAE_ADMIN_SENHA` só onde o admin deve ser criado

**Tests**: none
**Gate**: build

---

## Checks

Cada prova é um comando próprio, julgado pelo código de saída. O Surefire falha quando o filtro não seleciona nenhum teste (`failIfNoSpecifiedTests`), então um nome errado aparece como falha. Os nomes dos testes podem ser ajustados durante a task; a checagem é atualizada junto.

**C1** - O projeto compila com o SDK S3 declarado (GLOC-39, AC 1)
Proof: `./mvnw -q compile`

**C2** - Sem as variáveis do R2, a aplicação sobe e a foto sai só com a chave (GLOC-40, AC 2)
Proof: `./mvnw -q test -Dtest='ArmazenamentoSemR2Tests'`

**C3** - Com o R2 configurado, `S3Client` e `S3Presigner` usam o mesmo endpoint e a URL pública usa o endereço da CDN (GLOC-41, AC 3)
Proof: `./mvnw -q test -Dtest='ArmazenamentoComR2Tests'`

**C4** - A tabela `administrador` tem as colunas de conta, `tipo_perfil = 'ADMIN'`, índices únicos sem diferenciar maiúsculas e RLS (GLOC-01, AC 1)
Proof: `./mvnw -q test -Dtest='AdministradorSchemaTests'`

**C5** - Com as variáveis e sem admin, a subida cria o admin `admin` ATIVO e com primeiro acesso pendente (GLOC-02, AC 2)
Proof: `./mvnw -q test -Dtest='AdminInicialTests#criaOAdminNaSubida*'`

**C6** - Com admin existente ou sem as variáveis, a subida não cria nem altera admin (GLOC-03, AC 3)
Proof: `./mvnw -q test -Dtest='AdminInicialTests#naoDuplica*,AdminInicialSemVariaveisTests'`

**C7** - Login de admin certo devolve 200 com JWT de `perfil = ADMIN` (GLOC-04, AC 4)
Proof: `./mvnw -q test -Dtest='LoginAdminTests#loginValido*'`

**C8** - Login inexistente e senha errada dão o mesmo 401; conta não ATIVO dá 403 (GLOC-05, AC 5)
Proof: `./mvnw -q test -Dtest='LoginAdminTests#login*Errad*,LoginAdminTests#contaNaoAtiva*'`

**C9** - `/contas/eu`, conclusão do primeiro acesso e troca de senha atendem o admin (GLOC-06, AC 6)
Proof: `./mvnw -q test -Dtest='ContaAdminTests'`

**C10** - `/api/v1/admin/**` sem token ou com token inválido dá 401 em Problem Details (GLOC-07, AC 1)
Proof: `./mvnw -q test -Dtest='SegurancaAdminTests#semToken*'`

**C11** - `/api/v1/admin/**` com token de USUARIO ou LOJA dá 403 em Problem Details (GLOC-08, AC 2)
Proof: `./mvnw -q test -Dtest='SegurancaAdminTests#tokenDe*Da403'`

**C12** - `/api/v1/admin/**` com token de ADMIN é atendida (GLOC-09, AC 3)
Proof: `./mvnw -q test -Dtest='SegurancaAdminTests#tokenDeAdmin*'`

**C13** - A migração cria `categoria` com as 11 categorias (GLOC-10, AC 1)
Proof: `./mvnw -q test -Dtest='GestaoLocaisSchemaTests#categorias*'`

**C14** - `GET /api/v1/categorias` sem token devolve as 11 por `nome` (GLOC-11, AC 2)
Proof: `./mvnw -q test -Dtest='CategoriasTests'`

**C15** - Cadastro válido dá 201 com `Location`, `situacao = ATIVO`, `criadoPor` do admin e sem login de loja (GLOC-12, AC 1)
Proof: `./mvnw -q test -Dtest='AdminLocaisCadastroTests#cadastroValido*'`

**C16** - Cada campo obrigatório ausente ou fora da regra dá 400 com o campo em `campos` (GLOC-13, AC 2)
Proof: `./mvnw -q test -Dtest='AdminLocaisCadastroTests#campoObrigatorio*,AdminLocaisCadastroTests#campoForaDaRegra*'`

**C17** - Os campos opcionais podem faltar (GLOC-14, AC 3)
Proof: `./mvnw -q test -Dtest='AdminLocaisCadastroTests#soComObrigatorios*'`

**C18** - Categoria inexistente dá 400 em `campos.categoriaId` (GLOC-15, AC 4)
Proof: `./mvnw -q test -Dtest='AdminLocaisCadastroTests#categoriaInexistente*'`

**C19** - Horário inválido ou sobreposto, inclusive o que passa da meia-noite, dá 400 em `campos.horarios` (GLOC-16, AC 5)
Proof: `./mvnw -q test -Dtest='AdminLocaisCadastroTests#horario*'`

**C20** - Mais de 10 fotos ou foto repetida dá 400 em `campos.fotos` (GLOC-17, AC 6)
Proof: `./mvnw -q test -Dtest='AdminLocaisCadastroTests#foto*'`

**C21** - Evento exige `inicio` e `fim` com `fim > inicio` e recusa horários; não evento recusa período (GLOC-18, AC 7)
Proof: `./mvnw -q test -Dtest='AdminLocaisCadastroTests#evento*,AdminLocaisCadastroTests#periodoForaDeEvento*'`

**C22** - Nome repetido é aceito (GLOC-19, AC 8)
Proof: `./mvnw -q test -Dtest='AdminLocaisCadastroTests#nomeRepetido*'`

**C23** - Campos do servidor no corpo são ignorados (GLOC-20, AC 9)
Proof: `./mvnw -q test -Dtest='AdminLocaisCadastroTests#camposDoServidor*'`

**C24** - A lista é paginada por `nome` e mostra ativos, desativados e eventos encerrados (GLOC-21, AC 1)
Proof: `./mvnw -q test -Dtest='AdminLocaisConsultaTests#lista*'`

**C25** - A lista filtra por situação, categoria e nome (GLOC-22, AC 2)
Proof: `./mvnw -q test -Dtest='AdminLocaisConsultaTests#filtr*'`

**C26** - Padrão `pagina = 0`, `tamanho = 20`; fora dos limites dá 400 (GLOC-23, AC 3)
Proof: `./mvnw -q test -Dtest='AdminLocaisConsultaTests#paginacao*'`

**C27** - O detalhe traz o local completo com histórico; id inexistente dá 404 (GLOC-24, AC 4)
Proof: `./mvnw -q test -Dtest='AdminLocaisConsultaTests#detalhe*'`

**C28** - `PUT` válido substitui os dados e grava `atualizadoPor` e `atualizadoEm` (GLOC-25, AC 1)
Proof: `./mvnw -q test -Dtest='AdminLocaisEdicaoTests#edicaoValida*'`

**C29** - `PUT` inválido dá 400 e não altera nada (GLOC-26, AC 2)
Proof: `./mvnw -q test -Dtest='AdminLocaisEdicaoTests#edicaoInvalida*'`

**C30** - `PUT` em id inexistente dá 404 (GLOC-27, AC 3)
Proof: `./mvnw -q test -Dtest='AdminLocaisEdicaoTests#edicaoDeIdInexistente*'`

**C31** - Local desativado pode ser editado e continua desativado (GLOC-28, AC 4)
Proof: `./mvnw -q test -Dtest='AdminLocaisEdicaoTests#editarDesativado*'`

**C32** - Editar uma loja não mexe no login dela (GLOC-29, AC 5)
Proof: `./mvnw -q test -Dtest='AdminLocaisEdicaoTests#editarLoja*'`

**C33** - Desativar dá 204, grava `desativadoPor` e `desativadoEm`, e repetir não altera nada (GLOC-30, AC 1)
Proof: `./mvnw -q test -Dtest='AdminLocaisDesativacaoTests#desativar*'`

**C34** - Reativar dá 204, limpa o histórico de desativação, e repetir não altera nada (GLOC-31, AC 2)
Proof: `./mvnw -q test -Dtest='AdminLocaisDesativacaoTests#reativar*'`

**C35** - Desativar não apaga o local, os horários nem as fotos (GLOC-32, AC 3)
Proof: `./mvnw -q test -Dtest='AdminLocaisDesativacaoTests#naoApaga*'`

**C36** - Loja desativada continua logando (GLOC-33, AC 4)
Proof: `./mvnw -q test -Dtest='AdminLocaisDesativacaoTests#lojaDesativada*'`

**C37** - Desativar ou reativar id inexistente dá 404 (GLOC-34, AC 5)
Proof: `./mvnw -q test -Dtest='AdminLocaisDesativacaoTests#idInexistente*'`

**C38** - Local desativado e evento encerrado ficam fora de `/area` e `/proximos` (GLOC-35, AC 1)
Proof: `./mvnw -q test -Dtest='DescobertaTests#foraDoMapa*'`

**C39** - Evento futuro aparece no mapa (GLOC-36, AC 2)
Proof: `./mvnw -q test -Dtest='DescobertaTests#eventoFuturo*'`

**C40** - `aceitaInteracao` é falso para inexistente, desativado e evento encerrado, e verdadeiro para ativo (GLOC-37, AC 3)
Proof: `./mvnw -q test -Dtest='DisponibilidadeDeLocalTests'`

**C41** - As linhas que já existiam em `local` continuam iguais e ATIVO (GLOC-38, AC 4)
Proof: `./mvnw -q test -Dtest='GestaoLocaisSchemaTests#linhasAntigas*'`

---

## Handoff

**Settled mid-build:** "Manter AD-001", "Seguir sem Python", "Inline, nesta sessão" (2026-11-29). T3: "Conferir só as 13" — `ContasSchemaTests#tabelaLocalGanhaColunasDeContaEPosicaoOpcional` passa a usar `containsAllEntriesOf` com as 13 colunas da CONTA-02; a lista completa (31) fica em `GestaoLocaisSchemaTests` (2026-11-29). Antes da T10: "Pode passar o verificador e antes de a gente startar T10, vamos revisar só a questão das três migrações do Supabase?" — provas e Verificador rodam antes da T10, e a T10 só começa depois da revisão das migrações com o usuário (2026-11-29). Depois da revisão: "o certo seria eu subir a branch e esperar a confirmação da minha equipe" — a T10 espera a aprovação do PR pela equipe; as migrações podem mudar até lá (2026-11-29).
**Dispatched:** Verificador independente, 2026-11-29, sobre HEAD `43a492c` (o usuário commitou T1 a T9) com as provas verdes em `proofs.md`. Retornou: FAIL com 3 findings (nome aparado, página alta com 500, matriz de segurança nas rotas reais), corrigidos no working tree; rodada 2 das provas verde.
**Walked:** não se aplica (feature sem tela).

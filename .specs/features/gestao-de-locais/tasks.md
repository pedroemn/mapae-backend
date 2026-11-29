# Gestão administrativa de locais Tasks

## Execution Protocol (MANDATORY -- do not skip)

Implement these tasks with the `tlc-spec-driven` skill: **activate it by name and follow its Execute flow and Critical Rules.** Do not search for skill files by filesystem path. The skill is the source of truth for the full flow (per-task cycle, sub-agent delegation, adequacy review, Verifier, discrimination sensor).

**If the skill cannot be activated, STOP and tell the user - do not proceed without it.**

Sem commits do agente (AD-001): cada task termina com o gate verde e as mudanças ficam no working tree.

---

**Design**: `.specs/features/gestao-de-locais/design.md`
**Status**: Draft (aguarda liberação do usuário para começar a T0)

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

- [ ] `./mvnw test` roda sem nenhuma variável `CLOUDFLARE_*` / `MAPAE_R2_*`
- [ ] Teste da URL pública com e sem o R2 configurado
- [ ] Gate check passes: `./mvnw test`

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

- [ ] Teste de schema da tabela `administrador` (colunas, índices, CHECK, RLS)
- [ ] Admin criado na subida; a segunda subida não duplica; sem variáveis, nada é criado
- [ ] Login 200 com `perfil = ADMIN`; 401 igual para login e senha errados; 403 para conta não ATIVO
- [ ] `/contas/eu`, primeiro acesso e troca de senha funcionam para o admin
- [ ] `ModularidadeTests` verde
- [ ] Gate check passes: `./mvnw test`

**Tests**: integration
**Gate**: full

---

### T2: Restringir `/api/v1/admin/**` a ADMIN

**What**: `JwtAuthenticationConverter` da claim `perfil`, regra `hasAuthority("PERFIL_ADMIN")` e `AccessDeniedHandler` em Problem Details.
**Where**: `src/main/java/br/com/mapae/compartilhado/seguranca/SegurancaConfig.java` (modify)
**Depends on**: T1
**Requirement**: GLOC-07, GLOC-08, GLOC-09

**Done when**:

- [ ] Sem token 401; USUARIO 403; LOJA 403; ADMIN passa (rota de teste ou a primeira rota real)
- [ ] As rotas públicas e `/contas/**` continuam como antes (`SegurancaTests`, `CorsTests` verdes)
- [ ] Gate check passes: `./mvnw test`

**Tests**: integration
**Gate**: full

---

### T3: Migração e mapeamento JPA dos locais

**What**: Migração `V<timestamp>__gestao_de_locais.sql` com `categoria` (11 categorias), colunas novas em `local`, `local_horario`, `local_foto`, índice de `situacao` e RLS. Entidades `Categoria`, `HorarioFuncionamento`, `FotoLocal`, o embeddable `Endereco`, os enums `SituacaoLocal`, `FaixaPreco` e `DiaSemana`, e os campos novos em `Local`.
**Where**: `src/main/resources/db/migration/`, `src/main/java/br/com/mapae/locais/dominio/`
**Depends on**: T2
**Requirement**: GLOC-10, GLOC-38

**Done when**:

- [ ] Sobe com `ddl-auto=validate`
- [ ] Teste de schema: colunas, CHECKs, FKs, unicidade das fotos, RLS e as 11 categorias
- [ ] As linhas que já existiam (local do V2 e loja) continuam iguais e com `situacao = ATIVO`
- [ ] Gate check passes: `./mvnw test`

**Tests**: integration
**Gate**: full

---

### T4: `GET /api/v1/categorias`

**What**: `CategoriasController` público.
**Where**: `src/main/java/br/com/mapae/locais/web/CategoriasController.java`
**Depends on**: T3
**Requirement**: GLOC-11

**Done when**:

- [ ] Devolve as 11 categorias por `nome`, sem token
- [ ] Gate check passes: `./mvnw -q test -Dtest=CategoriasTests`

**Tests**: integration
**Gate**: quick

---

### T5: Cadastro e consulta pelo admin

**What**: `LocalRequest`, `LocalAdminResponse`, `GestaoDeLocais.cadastrar/buscar/listar`, `AdminLocaisController` (POST, GET lista, GET id), `LocalInvalidoException` e `LocalNaoEncontradoException`.
**Where**: `src/main/java/br/com/mapae/locais/aplicacao/GestaoDeLocais.java`, `src/main/java/br/com/mapae/locais/web/AdminLocaisController.java`
**Depends on**: T4
**Requirement**: GLOC-12 a GLOC-24

**Done when**:

- [ ] Cadastro válido 201 com `Location`, `situacao = ATIVO` e `criadoPor` = id do admin
- [ ] Um teste por campo obrigatório faltando ou fora da regra (400 com o campo)
- [ ] Categoria inexistente, horário sobreposto (inclusive o que passa da meia-noite), mais de 10 fotos, foto repetida, evento sem período, `fim <= inicio`, evento com horários e não evento com período: todos dão 400
- [ ] Nome repetido aceito; campos do servidor no corpo são ignorados
- [ ] Lista: paginação padrão, limites (400), filtros de situação, categoria e nome; mostra os desativados
- [ ] Detalhe 200 e 404
- [ ] Gate check passes: `./mvnw test`

**Tests**: integration
**Gate**: full

---

### T6: Edição

**What**: `PUT /api/v1/admin/locais/{id}` e `GestaoDeLocais.editar`.
**Where**: `src/main/java/br/com/mapae/locais/aplicacao/GestaoDeLocais.java` (modify)
**Depends on**: T5
**Requirement**: GLOC-25 a GLOC-29

**Done when**:

- [ ] Edição válida 200, com `atualizadoPor` e `atualizadoEm` gravados
- [ ] Corpo inválido 400 sem alterar nada no banco
- [ ] 404; local desativado editável e continua desativado
- [ ] Editar uma loja não mexe no login dela (o login da loja continua funcionando)
- [ ] Gate check passes: `./mvnw test`

**Tests**: integration
**Gate**: full

---

### T7: Desativação e reativação

**What**: `POST` e `DELETE /api/v1/admin/locais/{id}/desativacao`.
**Where**: `src/main/java/br/com/mapae/locais/web/AdminLocaisController.java` (modify)
**Depends on**: T6
**Requirement**: GLOC-30 a GLOC-34

**Done when**:

- [ ] 204 nas duas operações; repetir não altera nada (datas iguais)
- [ ] `desativadoPor` e `desativadoEm` gravados e limpos na reativação
- [ ] A linha, os horários e as fotos continuam no banco
- [ ] Loja desativada continua logando
- [ ] 404
- [ ] Gate check passes: `./mvnw test`

**Tests**: integration
**Gate**: full

---

### T8: Descoberta e `DisponibilidadeDeLocal`

**What**: Filtro `situacao = 'ATIVO' AND (fim IS NULL OR fim > now())` nas 4 queries do `LocalRepository`; a interface `DisponibilidadeDeLocal` como `@NamedInterface`.
**Where**: `src/main/java/br/com/mapae/locais/dominio/LocalRepository.java` (modify), `src/main/java/br/com/mapae/locais/aplicacao/DisponibilidadeDeLocal.java`
**Depends on**: T7
**Requirement**: GLOC-35, GLOC-36, GLOC-37

**Done when**:

- [ ] Desativado e evento encerrado fora de `/area` e de `/proximos` (com e sem raio, com e sem coordenadas)
- [ ] Evento futuro e reativado aparecem
- [ ] `aceitaInteracao`: falso para inexistente, desativado e evento encerrado; verdadeiro para ativo
- [ ] `ConsultasGeograficasTests` continua verde
- [ ] Gate check passes: `./mvnw verify`

**Tests**: integration
**Gate**: build

---

### T9: Documentação

**What**: Revisar as anotações do Swagger das rotas novas; atualizar a situação das ADs 040 a 051 em `docs/decisões.md` e o handoff no `.specs/STATE.md`.
**Where**: `docs/decisões.md`, `.specs/STATE.md`
**Depends on**: T8
**Requirement**: —

**Done when**:

- [ ] `DocumentacaoApiTests` verde, com as rotas de `/admin/**` usando o esquema Bearer
- [ ] Gate check passes: `./mvnw verify`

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

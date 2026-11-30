# Gestão administrativa de locais Design

**Spec**: `.specs/features/gestao-de-locais/spec.md`
**Status**: Draft (aguarda revisão da equipe)

---

## Architecture Overview

```
compartilhado (OPEN)
  seguranca: TipoPerfil (+ ADMIN), SegurancaConfig (/api/v1/admin/** → hasAuthority perfil ADMIN),
             Autenticador, DadosDeAcesso, ProvedorDeConta  (sem mudança de contrato)
  integracoes/cloudflare: R2Propriedades (novo), R2Config/R2Service condicionais

administracao (novo)                         locais
  dominio: Administrador,                      dominio: Local (+ descricao, categoria, Endereco, faixaPreco,
           AdministradorRepository                      inicio, fim, situacao, historico),
  aplicacao: ContasDeAdministrador                      Categoria, HorarioFuncionamento, FotoLocal,
     (login, ProvedorDeConta, criação                   SituacaoLocal, FaixaPreco, DiaSemana
      na subida)                               aplicacao: GestaoDeLocais (cadastro, consulta, edição,
  web: AdminsController (/auth/admins/login)              desativação), DisponibilidadeDeLocal (named interface)
                                               web: AdminLocaisController (/api/v1/admin/locais),
                                                    CategoriasController (/api/v1/categorias)
```

`locais` não conhece `administracao`. O controller lê o id do admin com `ContaAutenticada.de(token)` e grava esse id em `criado_por`, `atualizado_por` e `desativado_por`, sem chave estrangeira entre módulos (AD-005).

## Fluxo de uma requisição

```
POST /api/v1/admin/locais  (Bearer)
  → SegurancaConfig: autenticado? perfil ADMIN?  (401 / 403)
  → AdminLocaisController: @Valid LocalRequest   (400 + campos)
  → GestaoDeLocais.cadastrar(adminId, dados)
       categoria existe? horários sem sobreposição? fotos sem repetir? regra de evento?  (400 + campos)
  → LocalRepository.save → 201 + Location
```

## Code Reuse Analysis

| Component | Location | How to Use |
| --------- | -------- | ---------- |
| `DadosDeAcesso`, `Autenticador`, `EmissorDeToken` | `compartilhado/seguranca` | Conta e login do admin, sem caminho especial |
| `ProvedorDeConta` | `compartilhado/seguranca` | `ContasDeAdministrador` implementa; `/contas/eu` passa a atender ADMIN |
| `SenhaValida` | `compartilhado/seguranca` | Senha do admin criado na subida |
| `Cadastro.cepSoDigitos` | `compartilhado/seguranca` | CEP do endereço |
| `TratadorDeErros` | `compartilhado/web` | 400 com `campos` |
| `ConsultaGeograficaInvalidaException` | `locais/aplicacao` | Padrão de exceção `ErrorResponseException` |
| `ArmazenamentoService.obterUrlPublica` | `compartilhado/integracoes/cloudflare` | URL das fotos quando o R2 estiver configurado |
| `BancoDeTesteConfig` | `src/test` | PostGIS em container |

## Components

- **SegurancaConfig**: acrescentar `.requestMatchers("/api/v1/admin/**").hasAuthority("PERFIL_ADMIN")` antes do `anyRequest().permitAll()`, com um `JwtAuthenticationConverter` que transforma a claim `perfil` em `PERFIL_<valor>`. O 403 sai em Problem Details por um `AccessDeniedHandler` que usa o mesmo `HandlerExceptionResolver` do 401.
- **ContasDeAdministrador**: `entrar(login, senha)`, `ProvedorDeConta` (`perfil() = ADMIN`) e um `ApplicationRunner` que cria o admin quando `mapae.admin.email` e `mapae.admin.senha` existem e a tabela está vazia. Uma senha que não passa no `SenhaValida` impede a subida com mensagem clara.
- **GestaoDeLocais**: `cadastrar`, `buscar`, `listar(filtro, pagina, tamanho)`, `editar`, `desativar`, `reativar`. As validações entre campos (horários, evento, categoria, fotos) lançam `LocalInvalidoException` (400 com `campos`). Id inexistente lança `LocalNaoEncontradoException` (404).
- **DisponibilidadeDeLocal**: interface pública em `locais.aplicacao`, exposta como `@NamedInterface("disponibilidade")`, com implementação em `GestaoDeLocais` ou em um componente próprio.
- **LocalRepository**: as 4 queries nativas ganham `AND l.situacao = 'ATIVO' AND (l.fim IS NULL OR l.fim > now())`. A listagem do admin usa `JpaSpecificationExecutor` ou uma `@Query` com filtros opcionais.
- **R2**: `R2Propriedades` (`@ConfigurationProperties("mapae.r2")`, lido de `CLOUDFLARE_*`) e um único `@Bean ArmazenamentoService` em `R2Config`: com `bucket`, devolve o `R2Service`, com cliente e presigner no endpoint da conta; sem `bucket`, devolve o `ArmazenamentoSemR2`, que devolve a própria chave. Não usamos `@ConditionalOnProperty` porque ele trata a variável vazia (`${CLOUDFLARE_R2_BUCKET:}`) como presente.

## Data Models

### Tabela `administrador` (nova, módulo `administracao`)

Mesmas colunas de conta de `usuario`: `id`, `username`, `email`, `senha_hash`, `primeiro_acesso`, `status`, `tipo_perfil` (CHECK `= 'ADMIN'`), `criado_em`, `atualizado_em`, mais `nome`. Índices únicos `lower(username)` e `lower(email)`, e RLS ligado.

### Tabela `categoria` (nova)

| Coluna | Tipo | Regra |
| ------ | ---- | ----- |
| `id` | BIGINT identity | PK |
| `slug` | VARCHAR(40) | NOT NULL UNIQUE |
| `nome` | VARCHAR(60) | NOT NULL |
| `icone` | VARCHAR(40) | NOT NULL |

Preenchida na migração com as 11 categorias da spec (GLOC-10). RLS ligado.

### Colunas novas em `local` (todas anuláveis, AD-045)

| Coluna | Tipo | Regra no banco |
| ------ | ---- | -------------- |
| `descricao` | VARCHAR(2000) | — |
| `categoria_id` | BIGINT | FK `categoria(id)` |
| `logradouro` | VARCHAR(200) | — |
| `numero` | VARCHAR(20) | — |
| `complemento` | VARCHAR(100) | — |
| `bairro` | VARCHAR(100) | — |
| `cidade` | VARCHAR(100) | — |
| `uf` | VARCHAR(2) | CHECK `^[A-Z]{2}$` |
| `faixa_preco` | VARCHAR(20) | CHECK no enum |
| `inicio`, `fim` | TIMESTAMPTZ | CHECK `fim > inicio` quando os dois existem |
| `situacao` | VARCHAR(20) | NOT NULL DEFAULT `'ATIVO'`, CHECK `ATIVO`/`DESATIVADO` |
| `criado_por`, `atualizado_por`, `desativado_por` | BIGINT | id do admin, sem FK (módulos diferentes) |
| `local_criado_em`, `local_atualizado_em`, `desativado_em` | TIMESTAMPTZ | — |

O `cep` já existe e é reaproveitado no endereço. `criado_em` e `atualizado_em` já existem e pertencem à conta da loja (`DadosDeAcesso`), por isso o histórico do local usa nomes próprios.

### Tabela `local_horario` (nova)

`id`, `local_id` (FK com `ON DELETE CASCADE`), `dia_semana` (CHECK `SEGUNDA` a `DOMINGO`), `abre TIME`, `fecha TIME` (CHECK `abre <> fecha`). A sobreposição é validada no serviço. RLS ligado.

No JPA, `HorarioFuncionamento` é um `@Embeddable` numa `@ElementCollection` de `Local`. `abre` e `fecha` usam `LocalTimeJdbcType`, porque o `hibernate.jdbc.time_zone=UTC` deslocaria o `LocalTime` pelo fuso da JVM.

### Tabela `local_foto` (nova)

`id`, `local_id` (FK com `ON DELETE CASCADE`), `chave VARCHAR(500)` (não vazia), `ordem INTEGER` (0 a 9), `UNIQUE (local_id, chave)` e `UNIQUE (local_id, ordem)`, os dois `DEFERRABLE INITIALLY DEFERRED` para a edição poder reordenar. RLS ligado.

No JPA, as fotos são uma `@ElementCollection` de chaves (`List<String>`) com `@OrderColumn("ordem")`; não há entidade `FotoLocal`. O `Endereco` é um `@Embeddable` sem o `cep`, que continua em `Local` porque a coluna também serve à conta da loja.

### Índice

`idx_local_situacao` em `(situacao)`, para o filtro da descoberta.

### Extensão `unaccent`

Migração própria (`V20261129140000__habilitar_unaccent.sql`) que cria a extensão no schema `extensions`, como o PostGIS. A lista do admin filtra o nome com `lower(unaccent(nome)) LIKE`, e o serviço tira os acentos do termo e escapa `%`, `_` e `\` (GLOC-22).

## Contrato

### `LocalRequest` (POST e PUT)

```json
{
  "nome": "Encontro de Carros da Orla",
  "descricao": "Exposição de carros antigos.",
  "categoriaId": 10,
  "endereco": { "logradouro": "Av. Santos Dumont", "numero": null, "complemento": null,
                "bairro": "Atalaia", "cidade": "Aracaju", "uf": "SE", "cep": "49037-475" },
  "latitude": -10.98, "longitude": -37.04,
  "horarios": [],
  "faixaPreco": "BAIXO",
  "fotos": ["locais/encontro-carros/capa.jpg"],
  "inicio": "2026-11-30T16:00:00-03:00",
  "fim": "2026-11-30T22:00:00-03:00"
}
```

### `LocalAdminResponse`

Os campos do request, mais `id`, `categoria { id, slug, nome, icone }`, `fotos [{ chave, url, ordem }]`, `situacao`, `loja` (boolean), `criadoPor`, `criadoEm`, `atualizadoPor`, `atualizadoEm`, `desativadoPor` e `desativadoEm`.

### Rotas

| Método | Rota | Sucesso | Erros |
| ------ | ---- | ------- | ----- |
| POST | `/api/v1/auth/admins/login` | 200 | 400, 401, 403 |
| GET | `/api/v1/categorias` | 200 | — |
| POST | `/api/v1/admin/locais` | 201 + `Location` | 400, 401, 403 |
| GET | `/api/v1/admin/locais` | 200 página | 400, 401, 403 |
| GET | `/api/v1/admin/locais/{id}` | 200 | 401, 403, 404 |
| PUT | `/api/v1/admin/locais/{id}` | 200 | 400, 401, 403, 404 |
| POST | `/api/v1/admin/locais/{id}/desativacao` | 204 | 401, 403, 404 |
| DELETE | `/api/v1/admin/locais/{id}/desativacao` | 204 | 401, 403, 404 |

## Error Handling Strategy

| Error Scenario | Handling | User Impact |
| -------------- | -------- | ----------- |
| Sem token, token inválido ou expirado | `AuthenticationEntryPoint` atual | 401 Problem Details |
| Token sem perfil ADMIN | `AccessDeniedHandler` novo | 403 Problem Details |
| Campo inválido (anotação) | `TratadorDeErros` | 400 com `campos` |
| Regra entre campos | `LocalInvalidoException` | 400 com `campos` |
| Id inexistente | `LocalNaoEncontradoException` | 404 |
| Senha do admin inicial inválida | Falha na subida | A aplicação não sobe e diz qual variável corrigir |

## Riscos

- **Migrações no Supabase:** cada task usa uma migração nova; nunca alterar uma que já rodou (o checksum está gravado).
- **Rota esquecida:** o `SegurancaConfig` libera tudo que não está listado (AD-037). O teste do T2 percorre todas as rotas de `/admin/**`.
- **Fuso dos eventos:** `inicio` e `fim` são gravados em UTC (AD-012); o app converte para o horário local.
